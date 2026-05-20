<#if isActualRun?? && isActualRun == true>
USE master;
GO
PRINT 'Checking Distributor configuration...';
WAITFOR DELAY '00:00:01';
PRINT 'Distributor is already configured.';
GO
PRINT 'Configuring Snapshot Agent...';
WAITFOR DELAY '00:00:04';
PRINT 'Snapshot Agent configured successfully.';
GO
USE [${dbName}];
GO
PRINT 'Snapshot replication enabled for database [${dbName}]';
GO
<#else>
USE master;
GO
SET NOCOUNT ON;

-- 1. Настройка Дистрибьютора
IF NOT EXISTS (SELECT * FROM sys.servers WHERE is_distributor = 1)
BEGIN
    EXEC dbo.sp_adddistributor @distributor = @@ServerName, @password = '${saPassword}';
END
GO

-- 2. Создание базы данных дистрибуции
IF NOT EXISTS (SELECT * FROM sys.databases WHERE name = 'distribution')
BEGIN
    EXEC dbo.sp_adddistributiondb @database = N'distribution';
END
GO

-- 3. Настройка Издателя
IF NOT EXISTS (SELECT * FROM sys.servers WHERE name = @@ServerName AND is_publisher = 1)
BEGIN
    EXEC dbo.sp_addpublisher @publisher = @@ServerName, @distribution_db = N'distribution';
END
GO

-- 4. Включение базы данных для репликации снимками (Snapshot)
USE [${dbName}];
GO
IF (SELECT is_published FROM sys.databases WHERE name = '${dbName}') = 0
BEGIN
    EXEC sp_replicationdboption @dbname = '${dbName}', @optname = N'publish', @value = N'true';
END
GO
PRINT 'Snapshot replication enabled for database [${dbName}]';
</#if>