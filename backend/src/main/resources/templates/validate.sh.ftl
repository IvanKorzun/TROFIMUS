#!/bin/bash
# Скрипт автоматической пост-проверки (Post-check)
echo "Starting automated validation for SQL Server..."

# Проверка соединения и версии
sqlcmd -S localhost -U sa -P "${saPassword}" -No -Q "SELECT @@VERSION AS 'SQL Server Version';"

echo "Validation process finished."