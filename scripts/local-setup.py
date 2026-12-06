#!/usr/bin/env python3
"""Prepare the loopback-only table, index and demo profiles without replacing user data."""
import datetime
import json
import os
import re
import subprocess
import time
from urllib.parse import urlparse

INDEX_NAME = "GSI1"
INDEX_KEYS = [
    {"AttributeName": field, "KeyType": key_type}
    for field, key_type in (("ownerId", "HASH"), ("lifecycle", "HASH"), ("visibility", "HASH"),
                            ("updatedAt", "RANGE"), ("recipeId", "RANGE"))
]
INDEX = {"IndexName": INDEX_NAME, "KeySchema": INDEX_KEYS, "Projection": {"ProjectionType": "KEYS_ONLY"}}
KEY_ATTRIBUTES = ["PK", "SK", "ownerId", "lifecycle", "visibility", "updatedAt", "recipeId"]
LOCAL_ACTORS = ("dev-user-a", "dev-user-b")
INDEX_READY_TIMEOUT_SECONDS = 60
INDEX_POLL_INTERVAL_SECONDS = 0.25


def canonical_timestamp(value):
    """Preserve all nine Instant fractional digits; datetime microseconds would lose data."""
    match = re.fullmatch(r"(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d{1,9}))?Z", value)
    if not match:
        raise ValueError("Unsupported stored UTC timestamp")
    datetime.datetime.strptime(match[1], "%Y-%m-%dT%H:%M:%S")
    return match[1] + "." + (match[2] or "").ljust(9, "0") + "Z"


def verify_index(index):
    if index["KeySchema"] != INDEX_KEYS or index["Projection"]["ProjectionType"] != "KEYS_ONLY":
        raise SystemExit("Existing GSI1 has an incompatible schema; no data was replaced")


def normalize_existing_timestamps(aws, table):
    """Visit known owners through their markers; never scan or rewrite a whole recipe."""
    normalized = 0
    for actor in LOCAL_ACTORS:
        cursor = None
        while True:
            args = ["query", "--table-name", table, "--consistent-read", "--no-paginate",
                    "--key-condition-expression", "PK = :owner AND begins_with(SK, :prefix)",
                    "--expression-attribute-values", json.dumps({":owner": {"S": "USER#" + actor},
                                                               ":prefix": {"S": "OWNED_RECIPE#"}})]
            if cursor:
                args += ["--exclusive-start-key", json.dumps(cursor)]
            page = aws(*args)
            if page.returncode:
                raise SystemExit("Could not inspect local ownership markers")
            data = json.loads(page.stdout)
            for marker in data["Items"]:
                recipe_id = marker.get("recipeId", {}).get("S")
                if not recipe_id or marker.get("SK", {}).get("S") != "OWNED_RECIPE#" + recipe_id:
                    raise SystemExit("Malformed local ownership marker; no recipe was overwritten")
                key = {"PK": {"S": "RECIPE#" + recipe_id}, "SK": {"S": "META"}}
                read = aws("get-item", "--table-name", table, "--consistent-read", "--key", json.dumps(key),
                           "--projection-expression", "#entity, #owner, #id, #updated, #version",
                           "--expression-attribute-names", json.dumps({"#entity": "entityType", "#owner": "ownerId",
                               "#id": "recipeId", "#updated": "updatedAt", "#version": "version"}))
                if read.returncode:
                    raise SystemExit("Could not inspect a local recipe")
                item = json.loads(read.stdout).get("Item", {})
                if not item or item.get("ownerId", {}).get("S") != actor:
                    continue
                if item.get("entityType", {}).get("S") != "RECIPE" or item.get("recipeId", {}).get("S") != recipe_id:
                    raise SystemExit("Malformed local recipe identity; no recipe was overwritten")
                try:
                    old = item["updatedAt"]["S"]
                    new = canonical_timestamp(old)
                    version = item["version"]
                except (KeyError, ValueError, TypeError):
                    raise SystemExit("Malformed local recipe timestamp/revision; no recipe was overwritten")
                if new == old:
                    continue
                names = {"#updated": "updatedAt", "#owner": "ownerId", "#id": "recipeId",
                         "#entity": "entityType", "#version": "version"}
                values = {":new": {"S": new}, ":old": {"S": old}, ":owner": {"S": actor},
                          ":id": {"S": recipe_id}, ":entity": {"S": "RECIPE"}, ":version": version}
                updated = aws("update-item", "--table-name", table, "--key", json.dumps(key),
                              "--update-expression", "SET #updated = :new",
                              "--condition-expression", "#owner = :owner AND #id = :id AND #entity = :entity AND #updated = :old AND #version = :version",
                              "--expression-attribute-names", json.dumps(names),
                              "--expression-attribute-values", json.dumps(values))
                if updated.returncode:
                    raise SystemExit("Local recipe changed during setup; rerun setup (no conflicting write was overwritten)")
                normalized += 1
            cursor = data.get("LastEvaluatedKey")
            if not cursor:
                break
    return normalized


def main():
    endpoint = os.environ.get("RECIPE_DYNAMODB_ENDPOINT", "http://127.0.0.1:8000")
    table = os.environ.get("RECIPE_DYNAMODB_TABLE", "recipe-app-local")
    region = os.environ.get("RECIPE_DYNAMODB_REGION", "eu-south-2")
    uri = urlparse(endpoint)
    if uri.scheme != "http" or uri.hostname not in ("127.0.0.1", "localhost", "::1") or uri.username or uri.password:
        raise SystemExit("Only a local HTTP DynamoDB endpoint is allowed")
    env = dict(os.environ, AWS_ACCESS_KEY_ID="local", AWS_SECRET_ACCESS_KEY="local", AWS_EC2_METADATA_DISABLED="true")
    env.pop("AWS_SESSION_TOKEN", None)
    env.pop("AWS_PROFILE", None)
    prefix = ["aws", "dynamodb", "--endpoint-url", endpoint, "--region", region, "--no-cli-pager",
              "--cli-connect-timeout", "3", "--cli-read-timeout", "10"]

    def aws(*args):
        return subprocess.run(prefix + list(args), env=env, text=True, capture_output=True)

    described = aws("describe-table", "--table-name", table)
    if described.returncode:
        if "ResourceNotFoundException" not in described.stderr:
            raise SystemExit("Cannot connect to DynamoDB Local; start scripts/local-db.sh up first")
        created = aws("create-table", "--table-name", table, "--billing-mode", "PAY_PER_REQUEST",
                      "--attribute-definitions", json.dumps([{"AttributeName": key, "AttributeType": "S"} for key in KEY_ATTRIBUTES]),
                      "--key-schema", "AttributeName=PK,KeyType=HASH", "AttributeName=SK,KeyType=RANGE",
                      "--global-secondary-indexes", json.dumps([INDEX]))
        if created.returncode and "ResourceInUseException" not in created.stderr:
            raise SystemExit("Could not create local table")
    waited = aws("wait", "table-exists", "--table-name", table)
    if waited.returncode:
        raise SystemExit("Local table did not become available")
    # Fail clearly for an unrelated existing table rather than guessing its schema.
    schema = aws("describe-table", "--table-name", table)
    if schema.returncode:
        raise SystemExit("Could not inspect local table")
    info = json.loads(schema.stdout)["Table"]
    if {v["AttributeName"]: v["KeyType"] for v in info["KeySchema"]} != {"PK": "HASH", "SK": "RANGE"}:
        raise SystemExit("Existing table has an incompatible key schema")
    for actor in LOCAL_ACTORS:
        item = {"PK": {"S": "USER#" + actor}, "SK": {"S": "PROFILE"}, "entityType": {"S": "USER"}, "userId": {"S": actor}, "status": {"S": "ACTIVE"}}
        inserted = aws("put-item", "--table-name", table, "--item", json.dumps(item),
                       "--condition-expression", "attribute_not_exists(PK)")
        if inserted.returncode and "ConditionalCheckFailedException" not in inserted.stderr:
            raise SystemExit("Could not prepare local profile: " + actor)
        print(actor + (": existing profile preserved" if inserted.returncode else ": ACTIVE profile created"))
    for index in info.get("GlobalSecondaryIndexes", []):
        if index["IndexName"] == INDEX_NAME:
            verify_index(index)
    normalized = normalize_existing_timestamps(aws, table)
    if not any(index["IndexName"] == INDEX_NAME for index in info.get("GlobalSecondaryIndexes", [])):
        indexed = aws("update-table", "--table-name", table,
                      "--attribute-definitions", json.dumps([{"AttributeName": key, "AttributeType": "S"} for key in KEY_ATTRIBUTES[2:]]),
                      "--global-secondary-index-updates", json.dumps([{"Create": INDEX}]))
        if indexed.returncode:
            raise SystemExit("Could not add GSI1 to the local table; existing records were preserved")
    deadline = time.monotonic() + INDEX_READY_TIMEOUT_SECONDS
    while True:
        inspected = aws("describe-table", "--table-name", table)
        if inspected.returncode:
            raise SystemExit("Could not inspect local GSI1")
        indexes = json.loads(inspected.stdout)["Table"].get("GlobalSecondaryIndexes", [])
        index = next((index for index in indexes if index["IndexName"] == INDEX_NAME), None)
        if index:
            verify_index(index)
            if index.get("IndexStatus") == "ACTIVE":
                break
        if time.monotonic() >= deadline:
            raise SystemExit("Local GSI1 did not become active; rerun setup")
        time.sleep(INDEX_POLL_INTERVAL_SECONDS)
    print(f"GSI1 ready; normalized {normalized} existing timestamps without changing recipe revisions")
    print("DynamoDB Local ready: " + table + " at " + endpoint)


if __name__ == "__main__":
    main()
