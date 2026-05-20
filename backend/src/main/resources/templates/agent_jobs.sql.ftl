<#assign checkJob = (parameters.jobIntegrityName)!jobIntegrityName!"DB_Weekly_Check">
<#assign reindexJob = (parameters.jobReindexName)!jobReindexName!"DB_Daily_Rebuild">
<#assign startTime = (parameters.jobStartTime)!jobStartTime!"030000">
<#assign db = (parameters.dbName)!dbName!"LabDB">

USE msdb;
GO

PRINT '--- ОЖИДАНИЕ ГОТОВНОСТИ SQL AGENT ---';

-- 1. Цикл ожидания запуска Агента (макс 60 секунд)
DECLARE @agent_status INT;
DECLARE @retry_limit INT = 30;
DECLARE @attempt INT = 0;

WHILE @attempt < @retry_limit
BEGIN
    BEGIN TRY
        -- Пытаемся вызвать системную функцию проверки
        EXEC @agent_status = msdb.dbo.sp_is_sqlagent_starting;
        
        -- Если статус 0 - агент запущен и готов
        IF @agent_status = 0 BREAK;
    END TRY
    BEGIN CATCH
        -- Если функция еще недоступна, просто игнорируем ошибку
    END CATCH

    PRINT 'SQL Agent еще запускается... Ждем 2 секунды (Попытка ' + CAST(@attempt + 1 AS VARCHAR) + ')';
    WAITFOR DELAY '00:00:02';
    SET @attempt = @attempt + 1;
END

-- Небольшая дополнительная пауза для стабильности
WAITFOR DELAY '00:00:05';
GO

PRINT '--- СТАРТ НАСТРОЙКИ ЗАДАНИЙ ОБСЛУЖИВАНИЯ ---';

-- Удаляем старые джобы для корректного пересоздания
IF EXISTS (SELECT job_id FROM msdb.dbo.sysjobs WHERE name = N'${checkJob}')
    EXEC sp_delete_job @job_name = N'${checkJob}', @delete_unused_schedule = 1;

IF EXISTS (SELECT job_id FROM msdb.dbo.sysjobs WHERE name = N'${reindexJob}')
    EXEC sp_delete_job @job_name = N'${reindexJob}', @delete_unused_schedule = 1;
GO

-- СОЗДАЕМ ЗАДАНИЕ: CHECKDB
EXEC dbo.sp_add_job @job_name = N'${checkJob}', @enabled = 1, @description = N'Авто-проверка целостности';
EXEC dbo.sp_add_jobstep @job_name = N'${checkJob}', @step_name = N'Step1', 
    @subsystem = N'TSQL', @command = N'DBCC CHECKDB ([${db}]);';
EXEC dbo.sp_add_jobserver @job_name = N'${checkJob}', @server_name = N'(local)';
GO

-- СОЗДАЕМ ЗАДАНИЕ: REINDEX
EXEC dbo.sp_add_job @job_name = N'${reindexJob}', @enabled = 1, @description = N'Авто-оптимизация индексов';
EXEC dbo.sp_add_jobstep @job_name = N'${reindexJob}', @step_name = N'Step1', 
    @subsystem = N'TSQL', @command = N'USE [${db}]; EXEC sp_MSforeachtable ''ALTER INDEX ALL ON ? REBUILD'';';
EXEC dbo.sp_add_jobserver @job_name = N'${reindexJob}', @server_name = N'(local)';
GO

-- НАСТРАИВАЕМ ОБЩЕЕ РАСПИСАНИЕ
IF NOT EXISTS (SELECT schedule_id FROM msdb.dbo.sysschedules WHERE name = N'Lab_Maintenance_Schedule')
    EXEC dbo.sp_add_schedule @schedule_name = N'Lab_Maintenance_Schedule', @freq_type = 4, @freq_interval = 1, @active_start_time = ${startTime};

EXEC sp_attach_schedule @job_name = N'${checkJob}', @schedule_name = N'Lab_Maintenance_Schedule';
EXEC sp_attach_schedule @job_name = N'${reindexJob}', @schedule_name = N'Lab_Maintenance_Schedule';
GO

PRINT 'Задания успешно созданы. Время запуска: ' + CAST(${startTime} AS VARCHAR);