USE [msdb];
GO

-- 1. Регистрируем сообщение об ошибке, если оно отсутствует (для пользовательских ошибок >= 50001)
-- Это необходимо, так как sp_add_alert проверяет существование message_id
IF ${alertErrorNumber} >= 50001
BEGIN
    IF NOT EXISTS (SELECT * FROM sys.messages WHERE message_id = ${alertErrorNumber})
    BEGIN
        PRINT 'Registering custom error message ${alertErrorNumber}...';
        EXEC sp_addmessage 
            @msgnum = ${alertErrorNumber}, 
            @severity = 16, 
            @msgtext = N'Lab Alert Message for Error ${alertErrorNumber}.', 
            @lang = 'us_english';
    END
END
GO

-- 2. Создаем оператора, если его нет
IF NOT EXISTS (SELECT name FROM sysoperators WHERE name = N'LabAdmin')
BEGIN
    EXEC sp_add_operator @name = N'LabAdmin', 
        @enabled = 1, 
        @email_address = N'${adminEmail!"admin@lab7.com"}';
END
GO

-- 3. Удаляем старый алерт, если он существует
IF EXISTS (SELECT name FROM sysalerts WHERE name = N'${alertName}')
BEGIN
    EXEC sp_delete_alert @name = N'${alertName}';
END
GO

-- 4. Создаем алерт на конкретный номер ошибки
PRINT 'Creating alert for Error ${alertErrorNumber}...';
EXEC sp_add_alert @name = N'${alertName}', 
    @message_id = ${alertErrorNumber}, 
    @severity = 0, 
    @enabled = 1, 
    @delay_between_responses = 0, 
    @include_event_description_in = 1;
GO

-- 5. Назначаем уведомление
EXEC sp_add_notification @alert_name = N'${alertName}', 
    @operator_name = N'LabAdmin', 
    @notification_method = 1; -- Email
GO

PRINT 'Alert for Error ${alertErrorNumber} has been successfully created.';