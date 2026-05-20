USE master;
GO

-- Переключаем модель восстановления на FULL для возможности создания логов транзакций
ALTER DATABASE [${dbName}] SET RECOVERY FULL;
GO

-- 1. Создаем полный бэкап (Full Backup)
BACKUP DATABASE [${dbName}]
TO DISK = '/var/opt/mssql/backups/${dbName}_full.bak'
WITH INIT, FORMAT, NAME = 'Full Backup of ${dbName}';
GO

-- Симулируем активность в базе...
WAITFOR DELAY '00:00:05';
GO

-- 2. Создаем разностный бэкап (Differential Backup)
BACKUP DATABASE [${dbName}]
TO DISK = '/var/opt/mssql/backups/${dbName}_diff.bak'
WITH DIFFERENTIAL, INIT, NAME = 'Differential Backup of ${dbName}';
GO

-- Симулируем активность в базе...
WAITFOR DELAY '00:00:05';
GO

-- 3. Создаем журнальный бэкап (Transaction Log Backup)
BACKUP LOG [${dbName}]
TO DISK = '/var/opt/mssql/backups/${dbName}_log.trn'
WITH INIT, NAME = 'Transaction Log Backup of ${dbName}';
GO