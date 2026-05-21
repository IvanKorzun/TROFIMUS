
USE master;
GO

-- 1. ЭКСПОРТ СЕРТИФИКАТА (на Primary)
IF EXISTS (SELECT * FROM sys.certificates WHERE name = 'TDE_Cert')
BEGIN
    PRINT 'Exporting certificate TDE_Cert to shared storage...';
    BACKUP CERTIFICATE [TDE_Cert] 
    TO FILE = '/var/opt/mssql/backups/TDE_Transfer.cer'
    WITH PRIVATE KEY (
        FILE = '/var/opt/mssql/backups/TDE_Transfer.key',
        ENCRYPTION BY PASSWORD = 'TDE_P@ssw0rd!'
    );
END
GO

-- 2. ИМПОРТ И ПОДГОТОВКА (на Secondary)
PRINT 'Preparing Secondary Node...';
EXEC ('
    USE master;
    IF NOT EXISTS (SELECT * FROM sys.symmetric_keys WHERE name LIKE ''%MS_DatabaseMasterKey%'')
        CREATE MASTER KEY ENCRYPTION BY PASSWORD = ''StrongP@ssw0rd!'';

    IF EXISTS (SELECT * FROM sys.certificates WHERE name = ''TDE_Cert'')
        DROP CERTIFICATE [TDE_Cert];

    CREATE CERTIFICATE [TDE_Cert]
    FROM FILE = ''/var/opt/mssql/backups/TDE_Transfer.cer''
    WITH PRIVATE KEY (
        FILE = ''/var/opt/mssql/backups/TDE_Transfer.key'',
        DECRYPTION BY PASSWORD = ''TDE_P@ssw0rd!''
    );
') AT [SECONDARY_NODE];
GO

-- 3. БЭКАП БАЗЫ НА PRIMARY
ALTER DATABASE [LabDB] SET RECOVERY FULL;
BACKUP DATABASE [LabDB] TO DISK = '/var/opt/mssql/backups/LabDB_ls_init.bak' WITH INIT, FORMAT;
GO

-- 4. ВОССТАНОВЛЕНИЕ НА SECONDARY В РЕЖИМ STANDBY
EXEC ('
    USE master;
    IF DB_ID(''LabDB'') IS NOT NULL
        ALTER DATABASE [LabDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;

    RESTORE DATABASE [LabDB]
    FROM DISK = ''/var/opt/mssql/backups/LabDB_ls_init.bak''
    -- ГЛАВНЫЙ ФЛАГ: STANDBY (база будет ONLINE / READ_ONLY)
    WITH STANDBY = ''/var/opt/mssql/backups/LabDB_undo.bak'', 
    MOVE ''LabDB_Primary'' TO ''/var/opt/mssql/data/LabDB_Primary.mdf'',
    MOVE ''LabDB_Log'' TO ''/var/opt/mssql/data/LabDB_Log.ldf'',
    MOVE ''ProjectData_Extra'' TO ''/var/opt/mssql/data/ProjectData_Extra.ndf'',
    REPLACE;
') AT [SECONDARY_NODE];
GO
PRINT '--- LOG SHIPPING INITIALIZED IN STANDBY MODE ---';