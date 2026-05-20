<#assign db = (parameters.dbName)!dbName!"LabDB">
<#assign secondary = (parameters.linkedServerName)!linkedServerName!"SECONDARY_NODE">

USE master;
GO
PRINT '--- LOG SHIPPING: SYNC CYCLE START ---';

-- 1. Бэкап лога на Primary
BACKUP LOG [${db}] TO DISK = '/var/opt/mssql/backups/${db}_ls_log.trn' WITH INIT; 
GO

-- 2. Накат на Secondary
EXEC ('
    USE master;
    -- Выгоняем тех, кто читает базу на Secondary, иначе лог не накатится
    IF DB_ID(''${db}'') IS NOT NULL
        ALTER DATABASE [${db}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;

    RESTORE LOG [${db}] 
    FROM DISK = ''/var/opt/mssql/backups/${db}_ls_log.trn'' 
    WITH STANDBY = ''/var/opt/mssql/backups/${db}_undo.bak'';
    
    -- Возвращаем доступ для чтения
    ALTER DATABASE [${db}] SET MULTI_USER;
') AT [${secondary}];
GO
PRINT '--- SYNC COMPLETED: DATABASE IS STANDBY/READ_ONLY ---';