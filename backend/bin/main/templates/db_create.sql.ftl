USE master;
GO

-- 1. Удаляем базу, если она есть в памяти
IF DB_ID('${dbName}') IS NOT NULL
BEGIN
    ALTER DATABASE [${dbName}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE [${dbName}];
END
GO

PRINT '--- CREATING DATABASE: ${dbName} ---';

-- 2. Создаем базу с явными именами файлов. 
-- Я добавил суффикс _new, чтобы обойти заблокированные файлы (Error 5).
CREATE DATABASE [${dbName}]
 ON PRIMARY 
( 
    NAME = N'${dbName}_Data', 
    FILENAME = N'/var/opt/mssql/data/${dbName}_data_new.mdf', 
    SIZE = 10MB, 
    FILEGROWTH = 5MB 
), 
 FILEGROUP [${fgName!"FG_DATA2"}] 
( 
    NAME = N'${dbName}_Extra', 
    FILENAME = N'/var/opt/mssql/data/${dbName}_extra_new.ndf', 
    SIZE = 10MB, 
    FILEGROWTH = 5MB 
)
 LOG ON 
( 
    NAME = N'${dbName}_Log', 
    FILENAME = N'/var/opt/mssql/data/${dbName}_log_new.ldf', 
    SIZE = 5MB, 
    FILEGROWTH = 5MB 
);
GO

PRINT '--- SUCCESS: Database ${dbName} created with new files ---';