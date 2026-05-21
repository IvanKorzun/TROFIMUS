
USE master;
GO
PRINT '--- LOG SHIPPING: SYNC CYCLE START ---';

-- 1. Бэкап лога на Primary
BACKUP LOG [LabDB] TO DISK = '/var/opt/mssql/backups/LabDB_ls_log.trn' WITH INIT; 
GO

-- 2. Накат на Secondary
EXEC ('
    USE master;
    -- Выгоняем тех, кто читает базу на Secondary, иначе лог не накатится
    IF DB_ID(''LabDB'') IS NOT NULL
        ALTER DATABASE [LabDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;

    RESTORE LOG [LabDB] 
    FROM DISK = ''/var/opt/mssql/backups/LabDB_ls_log.trn'' 
    WITH STANDBY = ''/var/opt/mssql/backups/LabDB_undo.bak'';
    
    -- Возвращаем доступ для чтения
    ALTER DATABASE [LabDB] SET MULTI_USER;
') AT [SECONDARY_NODE];
GO
PRINT '--- SYNC COMPLETED: DATABASE IS STANDBY/READ_ONLY ---';