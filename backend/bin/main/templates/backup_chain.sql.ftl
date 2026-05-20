USE master;
GO

-- Переменная для пути, берем из параметров или ставим дефолт
<#assign bkpDir = backupPath!"/var/opt/mssql/backups">

-- Переключаем модель восстановления на FULL для возможности создания логов транзакций
ALTER DATABASE [${dbName}] SET RECOVERY FULL;
GO

-- 1. Создаем полный бэкап (Full Backup)
BACKUP DATABASE [${dbName}]
TO DISK = '${bkpDir}/${dbName}_full.bak'
WITH INIT, FORMAT, NAME = 'Full Backup of ${dbName}';
GO

-- Симулируем активность (чтобы бэкапы не были идентичными)
USE [${dbName}];
IF EXISTS (SELECT * FROM sys.tables WHERE name = 'LabLog')
    INSERT INTO LabLog (LogDate, Action) VALUES (GETDATE(), 'Full Backup Created');
GO
USE master;

-- 2. Создаем разностный бэкап (Differential Backup)
BACKUP DATABASE [${dbName}]
TO DISK = '${bkpDir}/${dbName}_diff.bak'
WITH DIFFERENTIAL, INIT, NAME = 'Differential Backup of ${dbName}';
GO

-- 3. Создаем журнальный бэкап (Transaction Log Backup)
BACKUP LOG [${dbName}]
TO DISK = '${bkpDir}/${dbName}_log.trn'
WITH INIT, NAME = 'Transaction Log Backup of ${dbName}';
GO

-- Проверка результата
SELECT name, physical_device_name, backup_size, type 
FROM msdb.dbo.backupset b
JOIN msdb.dbo.backupmediafamily m ON b.media_set_id = m.media_set_id
WHERE database_name = '${dbName}';