USE [${dbName}];
GO

-- Создаем таблицы для симуляции
IF OBJECT_ID('TableA') IS NULL CREATE TABLE TableA (ID INT PRIMARY KEY, Val NVARCHAR(50));
IF OBJECT_ID('TableB') IS NULL CREATE TABLE TableB (ID INT PRIMARY KEY, Val NVARCHAR(50));
GO

-- Наполняем данными
IF NOT EXISTS (SELECT 1 FROM TableA) INSERT INTO TableA (ID, Val) SELECT value, 'DataA_' + CAST(value AS NVARCHAR(10)) FROM GENERATE_SERIES(1, 100);
IF NOT EXISTS (SELECT 1 FROM TableB) INSERT INTO TableB (ID, Val) SELECT value, 'DataB_' + CAST(value AS NVARCHAR(10)) FROM GENERATE_SERIES(1, 100);
GO

USE master;
GO

IF EXISTS (SELECT * FROM sys.server_event_sessions WHERE name = 'Deadlock_Monitor')
    DROP EVENT SESSION [Deadlock_Monitor] ON SERVER;
GO

CREATE EVENT SESSION [Deadlock_Monitor] ON SERVER 
ADD EVENT sqlserver.xml_deadlock_report
ADD TARGET package0.event_file(SET filename=N'/var/opt/mssql/log/deadlock_report.xel')
WITH (STARTUP_STATE=ON);
GO

ALTER EVENT SESSION [Deadlock_Monitor] ON SERVER STATE = START;
GO