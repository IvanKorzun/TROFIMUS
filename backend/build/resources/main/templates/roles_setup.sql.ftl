<#-- Безопасное извлечение переменных с защитой от пустых значений -->
<#assign targetDb = (parameters.dbName)!dbName!"LabDB">
<#assign rName = (parameters.devRoleName)!devRoleName!"Developer_Role">
<#assign uCount = (parameters.devUserCount?c)!devUserCount!"3">
<#assign uPass = (parameters.userPassword)!userPassword!"SQLAdmin2026!">
<#assign uPrefix = (parameters.userPrefix)!userPrefix!"User_">

USE [${targetDb}];
GO

PRINT '--- НАСТРОЙКА РОЛЕЙ И ПОЛЬЗОВАТЕЛЕЙ ---';
PRINT 'Целевая база данных: ${targetDb}';

-- 1. Создаем роль, если её нет
IF NOT EXISTS (SELECT * FROM sys.database_principals WHERE name = '${rName}' AND type = 'R')
BEGIN
    CREATE ROLE [${rName}];
    PRINT 'Роль ${rName} успешно создана.';
END
GO

-- 2. Цикл создания пользователей
DECLARE @i INT = 1;
DECLARE @total INT = ${uCount};

WHILE @i <= @total
BEGIN
    DECLARE @currentName NVARCHAR(100) = '${uPrefix}' + CAST(@i AS NVARCHAR(10));
    DECLARE @sql NVARCHAR(MAX);
    
    -- Создание логина на уровне сервера
    SET @sql = 'IF NOT EXISTS (SELECT * FROM sys.server_principals WHERE name = ''' + @currentName + ''')
                CREATE LOGIN [' + @currentName + '] WITH PASSWORD = ''' + '${uPass}' + ''', CHECK_POLICY = OFF;';
    EXEC sp_executesql @sql;

    -- Создание пользователя в базе и привязка к роли
    SET @sql = 'USE [${targetDb}]; 
                IF NOT EXISTS (SELECT * FROM sys.database_principals WHERE name = ''' + @currentName + ''')
                    CREATE USER [' + @currentName + '] FOR LOGIN [' + @currentName + '];
                
                ALTER ROLE [${rName}] ADD MEMBER [' + @currentName + '];';
    EXEC sp_executesql @sql;

    PRINT 'Пользователь ' + @currentName + ' настроен.';
    SET @i = @i + 1;
END
GO

PRINT '--- НАСТРОЙКА ЗАВЕРШЕНА ---';