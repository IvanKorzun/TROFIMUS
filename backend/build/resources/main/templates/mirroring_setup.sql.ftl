<#assign db = (parameters.dbName)!dbName!"LabDB">

USE master;
GO

PRINT '--- НАСТРОЙКА DATABASE MIRRORING ---';

-- 1. Создаем Endpoint на PRIMARY (если нет)
IF NOT EXISTS (SELECT * FROM sys.endpoints WHERE name = 'Mirroring_Endpoint')
BEGIN
    PRINT 'Creating Mirroring Endpoint on Primary...';
    CREATE ENDPOINT [Mirroring_Endpoint] 
    STATE=STARTED 
    AS TCP (LISTENER_PORT = 5022) 
    FOR DATABASE_MIRRORING (ROLE=ALL);
END
GO

-- 2. Настройка на SECONDARY (через Linked Server)
PRINT 'Creating Mirroring Endpoint on Secondary Node...';
EXEC ('
    USE master;
    IF NOT EXISTS (SELECT * FROM sys.endpoints WHERE name = ''Mirroring_Endpoint'')
    BEGIN
        CREATE ENDPOINT [Mirroring_Endpoint] 
        STATE=STARTED 
        AS TCP (LISTENER_PORT = 5022) 
        FOR DATABASE_MIRRORING (ROLE=ALL);
    END
    
    -- ВАЖНО: Переводим базу из STANDBY (лог-шиппинг) в RESTORING (зеркало)
    -- Зеркалирование не работает с базой в режиме Standby
    IF DB_ID(''${db}'') IS NOT NULL
    BEGIN
        ALTER DATABASE [${db}] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
        RESTORE DATABASE [${db}] WITH NORECOVERY;
        ALTER DATABASE [${db}] SET MULTI_USER;
    END
') AT [SECONDARY_NODE];
GO

-- 3. УСТАНОВКА ПАРТНЕРСТВА
-- Сначала говорим ведомому (Secondary), кто его хозяин
PRINT 'Connecting Secondary to Primary...';
EXEC ('
    ALTER DATABASE [${db}] SET PARTNER = ''TCP://sql-primary:5022'';
') AT [SECONDARY_NODE];
GO

-- Теперь говорим главному (Primary), кто его зеркало
PRINT 'Connecting Primary to Secondary...';
ALTER DATABASE [${db}] SET PARTNER = 'TCP://sql-secondary:5022';
GO

PRINT '--- ЗЕРКАЛИРОВАНИЕ УСПЕШНО АКТИВИРОВАНО ---';