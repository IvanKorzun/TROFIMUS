USE [${dbName!"ProjectDB"}];
GO

<#-- Безопасное получение параметров из инпутов -->
<#assign roleName = devRoleName!"Developer_Role">
<#assign prefix = userPrefix!"User_">
<#assign pass = commonUserPassword!"DevUser_Pass2026!">

<#-- Проверяем, пришло ли число, если нет - ставим 5 -->
<#if devCount?? && devCount?has_content>
    <#assign count = devCount?number>
<#else>
    <#assign count = 5>
</#if>

PRINT '--- CREATING ROLE [${roleName}] AND ${count} USERS ---';

IF DATABASE_PRINCIPAL_ID('${roleName}') IS NULL 
    EXEC('CREATE ROLE [${roleName}]');

EXEC('GRANT SELECT, INSERT, UPDATE, DELETE TO [${roleName}]');

DECLARE @i INT = 1;
DECLARE @loginName NVARCHAR(50);
DECLARE @sql NVARCHAR(MAX);

WHILE @i <= ${count}
BEGIN
    SET @loginName = '${prefix}' + CAST(@i AS NVARCHAR);
    
    IF NOT EXISTS (SELECT * FROM sys.server_principals WHERE name = @loginName)
    BEGIN
        SET @sql = 'CREATE LOGIN ' + QUOTENAME(@loginName) + ' WITH PASSWORD = ''${pass}'', CHECK_POLICY = OFF';
        EXEC sp_executesql @sql;
    END

    IF NOT EXISTS (SELECT * FROM sys.database_principals WHERE name = @loginName)
    BEGIN
        SET @sql = 'CREATE USER ' + QUOTENAME(@loginName) + ' FOR LOGIN ' + QUOTENAME(@loginName) + '; ' +
                   'ALTER ROLE [${roleName}] ADD MEMBER ' + QUOTENAME(@loginName);
        EXEC sp_executesql @sql;
    END
    
    SET @i = @i + 1;
END

PRINT '--- SUCCESS: Role [${roleName}] and ${count} users created ---';