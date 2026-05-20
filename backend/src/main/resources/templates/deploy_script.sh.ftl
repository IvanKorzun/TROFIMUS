#!/bin/bash

# Exit immediately if a command exits with a non-zero status
set -e

LOG_FILE="deploy.log"
SA_PASSWORD="${saPassword}"
SERVER="localhost"
USER="sa"

echo "Starting deployment at $(date)" > "$LOG_FILE"
echo "----------------------------------------" >> "$LOG_FILE"

# Check if sqlcmd is available
if ! command -v sqlcmd &> /dev/null; then
    echo "Error: sqlcmd could not be found. Please install mssql-tools." | tee -a "$LOG_FILE"
    exit 1
fi

# Find all .sql files in the current directory, sort them alphabetically
SQL_FILES=$(ls *.sql 2>/dev/null | sort)

if [ -z "$SQL_FILES" ]; then
    echo "No .sql files found in the current directory." | tee -a "$LOG_FILE"
    exit 0
fi

for file in $SQL_FILES; do
    echo "Executing $file..." | tee -a "$LOG_FILE"
    
    # Execute the script and append output to log
    # -b: On error batch abort
    # -No: Trust server certificate
    if sqlcmd -S "$SERVER" -U "$USER" -P "$SA_PASSWORD" -No -b -i "$file" >> "$LOG_FILE" 2>&1; then
        echo "  [SUCCESS] $file executed successfully." | tee -a "$LOG_FILE"
    else
        echo "  [FAILED] Error executing $file. Check $LOG_FILE for details." | tee -a "$LOG_FILE"
        echo "Deployment aborted." | tee -a "$LOG_FILE"
        exit 1
    fi
    echo "----------------------------------------" >> "$LOG_FILE"
done

echo "Deployment completed successfully at $(date)" | tee -a "$LOG_FILE"
