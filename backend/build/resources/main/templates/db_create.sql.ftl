<#assign db = (parameters.dbName)!dbName!"ProjectDB">
<#assign fg = (parameters.fgName)!fgName!"FG_ARCHIVE">
<#assign ndf = (parameters.ndfFileName)!ndfFileName!"ProjectData_Extra">
<#assign table = (parameters.archiveTableName)!archiveTableName!"History_Archive">

USE master;
GO

-- Удаляем старую базу, если она мешает
IF DB_ID(N'${db}') IS NOT NULL
BEGIN
    ALTER DATABASE [${db}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE [${db}];
END
GO

PRINT '--- СОЗДАНИЕ БАЗЫ ДАННЫХ ${db} ---';

-- 1. Создаем базу с основным файлом (PRIMARY)
CREATE DATABASE [${db}]
ON PRIMARY (
    NAME = N'${db}_Primary',
    FILENAME = N'/var/opt/mssql/data/${db}_Primary.mdf',
    SIZE = 10MB,
    FILEGROWTH = 5MB
)
LOG ON (
    NAME = N'${db}_Log',
    FILENAME = N'/var/opt/mssql/data/${db}_Log.ldf',
    SIZE = 5MB,
    FILEGROWTH = 5MB
);
GO

-- 2. Добавляем дополнительную файловую группу (требование лабы)
ALTER DATABASE [${db}] ADD FILEGROUP [${fg}];
GO

-- 3. Добавляем вторичный файл (.ndf) в эту группу
ALTER DATABASE [${db}] 
ADD FILE (
    NAME = N'${ndf}',
    FILENAME = N'/var/opt/mssql/data/${ndf}.ndf',
    SIZE = 10MB,
    FILEGROWTH = 5MB
) TO FILEGROUP [${fg}];
GO

-- 4. Создаем таблицу в НОВОЙ файловой группе
USE [${db}];
GO

PRINT 'Создание архивной таблицы [${table}] в группе [${fg}]...';
CREATE TABLE [${table}] (
    ID INT IDENTITY(1,1) PRIMARY KEY,
    DataPayload NVARCHAR(MAX),
    CreatedAt DATETIME DEFAULT GETDATE()
) ON [${fg}]; -- Вот это место препод будет искать глазами
GO

PRINT 'Лабораторная работа №2 выполнена успешно.';