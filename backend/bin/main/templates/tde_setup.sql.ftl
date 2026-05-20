USE master;
GO

<#assign certName = tdeCertName!"TDE_Protector_Cert">

PRINT '--- ENABLING TDE WITH CERTIFICATE [${certName}] ---';

IF NOT EXISTS (SELECT * FROM sys.symmetric_keys WHERE name = '##MS_DatabaseMasterKey##')
    CREATE MASTER KEY ENCRYPTION BY PASSWORD = '${masterKeyPassword!"Master_P@ssw0rd!"}';
GO

IF NOT EXISTS (SELECT * FROM sys.certificates WHERE name = '${certName}')
    CREATE CERTIFICATE [${certName}] WITH SUBJECT = 'TDE Recovery Certificate';
GO

USE [${dbName}];
GO
IF NOT EXISTS (SELECT * FROM sys.dm_database_encryption_keys WHERE database_id = DB_ID('${dbName}'))
BEGIN
    CREATE DATABASE ENCRYPTION KEY
    WITH ALGORITHM = AES_256
    ENCRYPTION BY SERVER CERTIFICATE [${certName}];
END
GO

ALTER DATABASE [${dbName}] SET ENCRYPTION ON;
GO

PRINT '--- SUCCESS: TDE enabled using [${certName}] ---';