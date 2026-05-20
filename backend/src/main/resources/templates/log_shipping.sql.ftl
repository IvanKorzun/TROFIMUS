<#assign db = (parameters.dbName)!dbName!"LabDB">
<#assign secondary = (parameters.linkedServerName)!linkedServerName!"SECONDARY_NODE">

USE master;
GO

-- 1. Бэкап лога
BACKUP LOG [${db}] TO DISK = '/var/opt/mssql/backups/${db}_manual_log.trn' WITH INIT; 
GO

-- 2. Накат
EXEC ('
    USE master;
    IF DB_ID(''${db}'') IS NOT NULL
        ALTER DATABASE [${db}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;

    RESTORE LOG [${db}] 
    FROM DISK = ''/var/opt/mssql/backups/${db}_manual_log.trn'' 
    WITH STANDBY = ''/var/opt/mssql/backups/${db}_undo.bak'';

    ALTER DATABASE [${db}] SET MULTI_USER;
') AT [${secondary}];
GO