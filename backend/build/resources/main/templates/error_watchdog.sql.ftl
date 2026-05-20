USE msdb;
GO

IF EXISTS (SELECT job_id FROM sysjobs WHERE name = 'Error_50001_Watchdog')
    EXEC sp_delete_job @job_name = 'Error_50001_Watchdog';
GO

EXEC sp_add_job @job_name = 'Error_50001_Watchdog', @enabled = 1;
GO

EXEC sp_add_jobstep @job_name = 'Error_50001_Watchdog', 
    @step_name = 'Check_Log_And_Notify',
    @subsystem = 'TSQL',
    @command = N'
    SET NOCOUNT ON;
    SET QUOTED_IDENTIFIER ON;
    SET ANSI_NULLS ON;
    DECLARE @LastMinuteError INT = 0;
    CREATE TABLE #LogData (LogDate datetime, ProcessInfo nvarchar(max), Text nvarchar(max));
    
    -- Читаем последние ошибки 50001
    INSERT INTO #LogData EXEC xp_readerrorlog 0, 1, N''50001'';
    
    -- Проверяем, была ли ошибка за последние 2 минуты
    SELECT @LastMinuteError = COUNT(*) FROM #LogData WHERE LogDate > DATEADD(MINUTE, -2, GETDATE());

    IF @LastMinuteError > 0
    BEGIN
        EXEC msdb.dbo.sp_send_dbmail
            @profile_name = ''Lab7_MailProfile'',
            @recipients = ''${adminEmail!"kseshhhhhaa@yandex.by"}'',
            @subject = ''[SQL ALERT] Critical Error 50001 Detected'',
            @body = ''SQL Server Agent detected Error 50001 in the system log. Automatic notification triggered.'';
    END
    DROP TABLE #LogData;';
GO

EXEC sp_add_jobserver @job_name = 'Error_50001_Watchdog';
GO

-- Расписание: проверять каждую минуту
EXEC sp_add_schedule @schedule_name = 'EveryMinuteErrorCheck', @freq_type = 4, @freq_interval = 1, @freq_subday_type = 4, @freq_subday_interval = 1;
GO
EXEC sp_attach_schedule @job_name = 'Error_50001_Watchdog', @schedule_name = 'EveryMinuteErrorCheck';
GO
