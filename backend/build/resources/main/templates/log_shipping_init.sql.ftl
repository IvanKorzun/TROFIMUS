<#assign db = (parameters.dbName)!dbName!"LabDB">
<#assign pass = (parameters.saPassword)!saPassword!"SQLAdmin2026!">
<#assign certName = (parameters.tdeCertName)!tdeCertName!"TDE_Cert">
<#assign certPass = (parameters.certPassword)!certPassword!"TDE_P@ssw0rd!">

USE master;
GO

-- 1. ЭКСПОРТ СЕРТИФИКАТА (на Primary)
IF EXISTS (SELECT * FROM sys.certificates WHERE name = '${certName}')
BEGIN
    PRINT 'Exporting certificate ${certName} to shared storage...';
    BACKUP CERTIFICATE [${certName}] 
    TO FILE = '/var/opt/mssql/backups/TDE_Transfer.cer'
    WITH PRIVATE KEY (
        FILE = '/var/opt/mssql/backups/TDE_Transfer.key',
        ENCRYPTION BY PASSWORD = '${certPass}'
    );
END
GO

-- 2. ИМПОРТ И ПОДГОТОВКА (на Secondary)
PRINT 'Preparing Secondary Node...';
EXEC ('
    USE master;
    IF NOT EXISTS (SELECT * FROM sys.symmetric_keys WHERE name LIKE ''%MS_DatabaseMasterKey%'')
        CREATE MASTER KEY ENCRYPTION BY PASSWORD = ''${pass}'';

    IF EXISTS (SELECT * FROM sys.certificates WHERE name = ''${certName}'')
        DROP CERTIFICATE [${certName}];

    CREATE CERTIFICATE [${certName}]
    FROM FILE = ''/var/opt/mssql/backups/TDE_Transfer.cer''
    WITH PRIVATE KEY (
        FILE = ''/var/opt/mssql/backups/TDE_Transfer.key'',
        DECRYPTION BY PASSWORD = ''${certPass}''
    );
') AT [SECONDARY_NODE];
GO

-- 3. БЭКАП БАЗЫ НА PRIMARY
ALTER DATABASE [${db}] SET RECOVERY FULL;
BACKUP DATABASE [${db}] TO DISK = '/var/opt/mssql/backups/${db}_ls_init.bak' WITH INIT, FORMAT;
GO

-- 4. ВОССТАНОВЛЕНИЕ НА SECONDARY В РЕЖИМ STANDBY
EXEC ('
    USE master;
    IF DB_ID(''${db}'') IS NOT NULL
        ALTER DATABASE [${db}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;

    RESTORE DATABASE [${db}]
    FROM DISK = ''/var/opt/mssql/backups/${db}_ls_init.bak''
    -- ГЛАВНЫЙ ФЛАГ: STANDBY (база будет ONLINE / READ_ONLY)
    WITH STANDBY = ''/var/opt/mssql/backups/${db}_undo.bak'', 
    MOVE ''${db}_Primary'' TO ''/var/opt/mssql/data/${db}_Primary.mdf'',
    MOVE ''${db}_Log'' TO ''/var/opt/mssql/data/${db}_Log.ldf'',
    MOVE ''ProjectData_Extra'' TO ''/var/opt/mssql/data/ProjectData_Extra.ndf'',
    REPLACE;
') AT [SECONDARY_NODE];
GO
PRINT '--- LOG SHIPPING INITIALIZED IN STANDBY MODE ---';