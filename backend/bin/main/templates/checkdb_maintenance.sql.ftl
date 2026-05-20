USE [${dbName}];
GO

-- Проверка целостности базы данных
DBCC CHECKDB ([${dbName}]) WITH NO_INFOMSGS, TABLOCK;
GO

-- Пересоздание/реорганизация всех индексов в базе
DECLARE @sql NVARCHAR(MAX) = '';

SELECT @sql += 'ALTER INDEX ALL ON ' + QUOTENAME(s.name) + '.' + QUOTENAME(t.name) + ' REORGANIZE; '
FROM sys.tables t 
JOIN sys.schemas s ON t.schema_id = s.schema_id;

-- Выполняем сгенерированный скрипт
EXEC sp_executesql @sql;
GO
