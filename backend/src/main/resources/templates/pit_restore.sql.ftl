USE master;
GO

-- Переводим базу в single user mode, чтобы отключить активные сессии
IF EXISTS (SELECT 1 FROM sys.databases WHERE name = N'${dbName}' AND state_desc != 'RESTORING')
BEGIN
    ALTER DATABASE [${dbName}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
END
GO

BEGIN TRY
    -- Рассчитываем точное время отката с помощью T-SQL DATEADD
    DECLARE @RestoreTime DATETIME = DATEADD(second, -${restorePointSeconds!"3"}, GETDATE());
    PRINT '--- RESTORING DATABASE [${dbName}] TO POINT IN TIME: ' + CAST(@RestoreTime AS VARCHAR(50)) + ' ---';

    -- 1. Восстанавливаем Full Backup (с NORECOVERY для продолжения цепочки)
    RESTORE DATABASE [${dbName}] 
    FROM DISK = '/var/opt/mssql/backups/${dbName}_full.bak' 
    WITH NORECOVERY, REPLACE;

    -- 2. Восстанавливаем Differential Backup (с NORECOVERY)
    RESTORE DATABASE [${dbName}] 
    FROM DISK = '/var/opt/mssql/backups/${dbName}_diff.bak' 
    WITH NORECOVERY;

    -- 3. Накатываем журнал транзакций до указанной точки (STOPAT) и возвращаем базу в онлайн (RECOVERY)
    RESTORE LOG [${dbName}] 
    FROM DISK = '/var/opt/mssql/backups/${dbName}_log.trn' 
    WITH STOPAT = @RestoreTime, RECOVERY;
END TRY
BEGIN CATCH
    PRINT '--- Point-in-Time Restore FAILED. Reason: ' + ERROR_MESSAGE() + ' ---';
    PRINT '--- Bringing database back online by restoring Full backup only... ---';
    -- Если что-то пошло не так (например STOPAT раньше чем Diff), восстанавливаем хотя бы Full, чтобы база работала
    RESTORE DATABASE [${dbName}] FROM DISK = '/var/opt/mssql/backups/${dbName}_full.bak' WITH REPLACE, RECOVERY;
END CATCH
GO

-- Возвращаем многопользовательский режим
IF EXISTS (SELECT 1 FROM sys.databases WHERE name = N'${dbName}' AND state_desc = 'ONLINE')
BEGIN
    ALTER DATABASE [${dbName}] SET MULTI_USER;
END
GO