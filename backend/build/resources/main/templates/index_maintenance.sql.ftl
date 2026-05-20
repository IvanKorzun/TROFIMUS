USE [${dbName}];
GO
-- Обслуживание индексов: REBUILD для всех таблиц
DECLARE @sql NVARCHAR(MAX) = '';

SELECT @sql += 'ALTER INDEX ALL ON ' + QUOTENAME(s.name) + '.' + QUOTENAME(t.name) + ' REBUILD; '
FROM sys.tables t 
JOIN sys.schemas s ON t.schema_id = s.schema_id;

EXEC sp_executesql @sql;
PRINT 'Index maintenance completed successfully.';
GO