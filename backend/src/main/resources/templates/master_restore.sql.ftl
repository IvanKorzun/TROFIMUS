-- ВНИМАНИЕ: Восстановление базы master требует запуска SQL Server в single-user mode (-m)
-- Данный скрипт генерируется в образовательных целях.
-- Запускать через: sqlservr -m "SQLCMD" и вызов sqlcmd
BEGIN TRY
    RESTORE DATABASE master FROM DISK = '/var/opt/mssql/backups/master_lab4.bak' WITH REPLACE;
END TRY
BEGIN CATCH
    PRINT 'Note: Master restore requires single-user mode (-m). Skipping. Error: ' + ERROR_MESSAGE();
END CATCH
GO