#!/bin/bash

# Find all files, excluding node_modules, build directories, .git, and binary files
# Then print the filename and its contents, and pipe it all to pbcopy (macOS clipboard)

find . -type f \
  -not -path "*/node_modules/*" \
  -not -path "*/.git/*" \
  -not -path "*/build/*" \
  -not -path "*/dist/*" \
  -not -path "*/.gradle/*" \
  -not -name "*.jar" \
  -not -name "*.class" \
  -not -name "*.png" \
  -not -name "*.jpg" \
  -not -name "*.svg" \
  -not -name "*.ico" \
  -not -name "package-lock.json" \
  -exec sh -c 'echo "=== {} ==="; cat "{}"; echo "\n"' \; | pbcopy

echo "All project files have been copied to the clipboard!"
