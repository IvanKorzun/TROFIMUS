USE msdb;
GO

-- Удаляем старое задание, если оно есть
IF EXISTS (SELECT job_id FROM sysjobs WHERE name = N'Deadlock_Watchdog_Monitor')
    EXEC sp_delete_job @job_name = N'Deadlock_Watchdog_Monitor';
GO

-- Создаем задание Watchdog
EXEC sp_add_job @job_name = N'Deadlock_Watchdog_Monitor', @enabled = 1;
GO

-- Шаг парсинга Extended Events (как в отчете)
EXEC sp_add_jobstep @job_name = N'Deadlock_Watchdog_Monitor', 
    @step_name = N'Parse_XE_And_Notify',
    @subsystem = N'TSQL',
    @command = N'
    SET QUOTED_IDENTIFIER ON;
    SET ANSI_NULLS ON;
    DECLARE @IsDeadlockFound INT = 0;
    SELECT TOP 1 @IsDeadlockFound = 1
    FROM sys.fn_xe_file_target_read_file(''/var/opt/mssql/log/deadlock_report*.xel'', NULL, NULL, NULL)
    WHERE CAST(event_data AS XML).value(''(/event/@timestamp)[1]'', ''datetime2'') > DATEADD(MINUTE, -1, GETUTCDATE());

    IF @IsDeadlockFound = 1
    BEGIN
        EXEC msdb.dbo.sp_send_dbmail
            @profile_name = ''Lab7_MailProfile'',
            @recipients = ''${adminEmail!"admin@lab7.com"}'',
            @subject = ''[SQL ALERT] Deadlock Detected!'',
            @body = ''Captured deadlock. Check deadlock_report.xel'';
    END';
GO

EXEC sp_add_jobserver @job_name = N'Deadlock_Watchdog_Monitor', @server_name = N'(LOCAL)';
GO

-- Расписание раз в минуту
EXEC sp_add_schedule @schedule_name = N'RunEveryMinute', @freq_type = 4, @freq_interval = 1, @freq_subday_type = 4, @freq_subday_interval = 1;
GO
EXEC sp_attach_schedule @job_name = N'Deadlock_Watchdog_Monitor', @schedule_name = N'RunEveryMinute';
GO