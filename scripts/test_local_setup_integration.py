"""Opt-in migration check against an isolated DynamoDB Local table, never AWS."""
import json
import os
from pathlib import Path
import runpy
import subprocess
import sys
import unittest
import uuid

ROOT = Path(__file__).resolve().parents[1]
SETUP = ROOT / "scripts/local-setup.py"


@unittest.skipUnless(os.environ.get("RECIPE_DYNAMODB_TESTS") == "true", "Requires DynamoDB Local")
class LocalSetupIntegrationTest(unittest.TestCase):
    def test_upgrades_old_table_without_losing_content_revisions_or_profiles(self):
        table = "recipe-migration-test-" + str(uuid.uuid4())
        env = dict(os.environ, AWS_ACCESS_KEY_ID="local", AWS_SECRET_ACCESS_KEY="local",
                   AWS_EC2_METADATA_DISABLED="true", RECIPE_DYNAMODB_ENDPOINT="http://127.0.0.1:8000",
                   RECIPE_DYNAMODB_TABLE=table, RECIPE_DYNAMODB_REGION="eu-south-2", PYTHONDONTWRITEBYTECODE="1")
        env.pop("AWS_PROFILE", None)
        env.pop("AWS_SESSION_TOKEN", None)

        def aws(*args):
            result = subprocess.run(["aws", "dynamodb", "--endpoint-url", "http://127.0.0.1:8000",
                "--region", "eu-south-2", "--no-cli-pager", *args], env=env, text=True, capture_output=True, timeout=30)
            self.assertEqual(0, result.returncode, result.stderr)
            return json.loads(result.stdout or "{}")

        created = False
        try:
            aws("create-table", "--table-name", table, "--billing-mode", "PAY_PER_REQUEST",
                "--attribute-definitions", "AttributeName=PK,AttributeType=S", "AttributeName=SK,AttributeType=S",
                "--key-schema", "AttributeName=PK,KeyType=HASH", "AttributeName=SK,KeyType=RANGE")
            created = True
            profile = {"PK": {"S": "USER#dev-user-a"}, "SK": {"S": "PROFILE"}, "status": {"S": "DELETING"}}
            recipe = {key: {"S": value} for key, value in dict(PK="RECIPE#fixture", SK="META", entityType="RECIPE",
                ownerId="dev-user-a", recipeId="fixture", lifecycle="DRAFT", visibility="PRIVATE", title="Preserve me",
                updatedAt="2026-12-06T12:00:00.1234567Z", rawText="Synthetic body").items()}
            recipe.update(version={"N": "7"}, contentRevision={"N": "3"}, ingredients={"L": []}, steps={"L": []})
            marker = {"PK": {"S": "USER#dev-user-a"}, "SK": {"S": "OWNED_RECIPE#fixture"}, "recipeId": {"S": "fixture"}}
            for item in [profile, recipe, marker]:
                aws("put-item", "--table-name", table, "--item", json.dumps(item))
            for _ in range(2):
                result = subprocess.run([sys.executable, str(SETUP)], env=env, text=True, capture_output=True, timeout=90)
                self.assertEqual(0, result.returncode, result.stderr)
            key = lambda item: json.dumps({k: item[k] for k in ("PK", "SK")})
            stored = aws("get-item", "--table-name", table, "--key", key(recipe), "--consistent-read")["Item"]
            expected = dict(recipe, updatedAt={"S": "2026-12-06T12:00:00.123456700Z"})
            self.assertEqual(expected, stored)
            self.assertEqual(profile, aws("get-item", "--table-name", table, "--key", key(profile), "--consistent-read")["Item"])
            indexes = aws("describe-table", "--table-name", table)["Table"]["GlobalSecondaryIndexes"]
            schema = runpy.run_path(str(SETUP))
            self.assertEqual(schema["INDEX_KEYS"], indexes[0]["KeySchema"])
            self.assertEqual("KEYS_ONLY", indexes[0]["Projection"]["ProjectionType"])
            page = aws("query", "--table-name", table, "--index-name", "GSI1", "--key-condition-expression",
                "ownerId = :o AND lifecycle = :l AND visibility = :v", "--expression-attribute-values",
                json.dumps({":o": {"S": "dev-user-a"}, ":l": {"S": "DRAFT"}, ":v": {"S": "PRIVATE"}}))
            self.assertEqual(1, page["Count"])
        finally:
            if created:
                aws("delete-table", "--table-name", table)


if __name__ == "__main__":
    unittest.main()
