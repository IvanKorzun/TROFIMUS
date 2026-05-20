<#assign mHost = (parameters.mailServer)!mailServer!"mailhog">
<#assign mPort = (parameters.mailPort?c)!mailPort!1025>
<#assign mProfile = (parameters.mailProfileName)!mailProfileName!"Admin_Notifications">
<#assign mEmail = (parameters.adminEmail)!adminEmail!"dba@bsuir.by">

USE master;
GO

PRINT '--- ВКЛЮЧЕНИЕ СЛУЖБЫ DATABASE MAIL ---';
EXEC sp_configure 'show advanced options', 1;
RECONFIGURE;
EXEC sp_configure 'Database Mail XPs', 1;
RECONFIGURE;
GO

USE msdb;
GO

-- 1. Удаляем старый профиль и аккаунт, если они есть
IF EXISTS (SELECT * FROM sysmail_profile WHERE name = '${mProfile}')
    EXECUTE sysmail_delete_profile_sp @profile_name = '${mProfile}';

IF EXISTS (SELECT * FROM sysmail_account WHERE name = 'MailHog_Account')
    EXECUTE sysmail_delete_account_sp @account_name = 'MailHog_Account';
GO

-- 2. Создаем аккаунт (Указываем хост mailhog и порт 1025)
EXECUTE sysmail_add_account_sp
    @account_name = 'MailHog_Account',
    @description = 'Аккаунт для связи с MailHog в Docker',
    @email_address = '${mEmail}',
    @display_name = 'SQL Server Alert System',
    @mailserver_name = '${mHost}',
    @port = ${mPort},
    @enable_ssl = 0; -- В MailHog SSL не нужен
GO

-- 3. Создаем профиль
EXECUTE sysmail_add_profile_sp
    @profile_name = '${mProfile}',
    @description = 'Профиль для отправки технических уведомлений';
GO

-- 4. Привязываем аккаунт к профилю
EXECUTE sysmail_add_profileaccount_sp
    @profile_name = '${mProfile}',
    @account_name = 'MailHog_Account',
    @sequence_number = 1;
GO

-- 5. Делаем профиль общедоступным
EXECUTE sysmail_add_principalprofile_sp
    @profile_name = '${mProfile}',
    @principal_name = 'public',
    @is_default = 1;
GO

PRINT 'Database Mail успешно настроен. Профиль: ${mProfile}, Сервер: ${mHost}:${mPort}';