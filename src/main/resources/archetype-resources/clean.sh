#!/usr/bin/env bash

set -euo pipefail

echo "Cleaning bundled features.user sample slice..."

if [ ! -f "pom.xml" ] || [ ! -d "src/main/java" ]; then
    echo "Error: run this script from the generated project root."
    exit 1
fi

PACKAGE_PATH=$(find src/main/java -name "Bootstrap.java" | head -1 | sed 's|/Bootstrap.java||' | sed 's|^src/main/java/||')

if [ -z "$PACKAGE_PATH" ]; then
    echo "Error: unable to detect the generated Java package path from Bootstrap.java."
    exit 1
fi

echo "Detected package path: $PACKAGE_PATH"

# Remove the vertical User feature slice and its tests in one step.
rm -rf "src/main/java/${PACKAGE_PATH}/features/user"
rm -rf "src/test/java/${PACKAGE_PATH}/features/user"
rm -f src/main/resources/db/migration/V1__create_user_table.sql
rm -f docs/api-reference.md

# Retain explicit directory anchors for new vertical features and migrations.
mkdir -p "src/main/java/${PACKAGE_PATH}/features"
mkdir -p "src/main/resources/db/migration"
if [ -z "$(ls -A "src/main/java/${PACKAGE_PATH}/features")" ]; then
    touch "src/main/java/${PACKAGE_PATH}/features/.gitkeep"
fi
if [ -z "$(ls -A "src/main/resources/db/migration")" ]; then
    touch "src/main/resources/db/migration/.gitkeep"
fi

# Keep development/test identities available, without sample-specific user authorities.
for CONFIG_FILE in conf/application-dev.yml src/test/resources/application-test.yml; do
    if [ -f "$CONFIG_FILE" ]; then
        CONFIG_FILE_TMP="${CONFIG_FILE}.tmp"
        awk '{
            gsub(/authorities: "users:read,users:write,users:delete"/, "authorities: \"\"")
            print
        }' "$CONFIG_FILE" > "$CONFIG_FILE_TMP"
        if cmp -s "$CONFIG_FILE" "$CONFIG_FILE_TMP"; then
            rm -f "$CONFIG_FILE_TMP"
        else
            mv "$CONFIG_FILE_TMP" "$CONFIG_FILE"
        fi
    fi
done

# Remove links and quick-start curl blocks that apply only to the deleted User sample.
for README_FILE in README.md README.en.md; do
    if [ -f "$README_FILE" ]; then
        README_FILE_TMP="${README_FILE}.tmp"
        awk '
            /\(docs\/api-reference\.md\)/ { next }
            /^Call an authenticated development endpoint:/ { dropping_user_example = 1; next }
            /^调用需要认证的开发接口：/ { dropping_user_example = 1; next }
            dropping_user_example && /^In development, API documentation/ {
                dropping_user_example = 0
            }
            dropping_user_example && /^开发环境的 API 文档地址为/ {
                dropping_user_example = 0
            }
            dropping_user_example { next }
            { print }
        ' "$README_FILE" > "$README_FILE_TMP"
        if cmp -s "$README_FILE" "$README_FILE_TMP"; then
            rm -f "$README_FILE_TMP"
        else
            mv "$README_FILE_TMP" "$README_FILE"
        fi
    fi
done

if [ -f llms.txt ]; then
    LLMS_FILE_TMP="llms.txt.tmp"
    awk '
        /\(docs\/api-reference\.md\)/ { next }
        /^- `User/ { next }
        /`V1__create_user_table\.sql`/ { next }
        /`UserStatus\.DELETED`/ { next }
        /\/api\/v1\/users/ { next }
        { print }
    ' llms.txt > "$LLMS_FILE_TMP"
    if cmp -s llms.txt "$LLMS_FILE_TMP"; then
        rm -f "$LLMS_FILE_TMP"
    else
        mv "$LLMS_FILE_TMP" llms.txt
    fi
fi

find src -type d -empty -delete 2>/dev/null || true

echo ""
echo "Sample cleanup complete. Retained platform.*, ArchitectureBoundaryTest, and Agent workflows."
