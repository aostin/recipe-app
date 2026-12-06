#!/usr/bin/env python3
"""Create the local table and missing demo profiles without overwriting existing data."""
import json
import os
import subprocess
import sys
from urllib.parse import urlparse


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
    prefix = ["aws", "dynamodb", "--endpoint-url", endpoint, "--region", region, "--no-cli-pager"]

    def aws(*args):
        return subprocess.run(prefix + list(args), env=env, text=True, capture_output=True)

    described = aws("describe-table", "--table-name", table)
    if described.returncode:
        if "ResourceNotFoundException" not in described.stderr:
            raise SystemExit("Cannot connect to DynamoDB Local; start scripts/local-db.sh up first")
        created = aws("create-table", "--table-name", table, "--billing-mode", "PAY_PER_REQUEST",
                      "--attribute-definitions", "AttributeName=PK,AttributeType=S", "AttributeName=SK,AttributeType=S",
                      "--key-schema", "AttributeName=PK,KeyType=HASH", "AttributeName=SK,KeyType=RANGE")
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
    for actor in ("dev-user-a", "dev-user-b"):
        item = {"PK": {"S": "USER#" + actor}, "SK": {"S": "PROFILE"}, "entityType": {"S": "USER"}, "userId": {"S": actor}, "status": {"S": "ACTIVE"}}
        inserted = aws("put-item", "--table-name", table, "--item", json.dumps(item),
                       "--condition-expression", "attribute_not_exists(PK)")
        if inserted.returncode and "ConditionalCheckFailedException" not in inserted.stderr:
            raise SystemExit("Could not prepare local profile: " + actor)
        print(actor + (": existing profile preserved" if inserted.returncode else ": ACTIVE profile created"))
    print("DynamoDB Local ready: " + table + " at " + endpoint)


if __name__ == "__main__":
    main()
