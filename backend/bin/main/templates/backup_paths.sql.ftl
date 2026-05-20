USE master;
GO

PRINT '--- SETTING DEFAULT BACKUP DIRECTORY ---';

-- 1. Прописываем путь в реестр (это стандартная операция)
EXEC xp_instance_regwrite 
    N'HKEY_LOCAL_MACHINE', 
    N'Software\Microsoft\MSSQLServer\MSSQLServer', 
    N'BackupDirectory', 
    REG_SZ, 
    N'${backupPath!"/var/opt/mssql/backups"}';
GO

-- 2. Создаем подпапку напрямую (xp_create_subdir работает без xp_cmdshell)
EXEC xp_create_subdir N'${backupPath!"/var/opt/mssql/backups"}';
GO

PRINT '--- SUCCESS: Backup directory set to ${backupPath!"/var/opt/mssql/backups"} ---';
GO

-- 3. Проверяем, что путь сохранился
EXEC xp_instance_regread 
    N'HKEY_LOCAL_MACHINE', 
    N'Software\Microsoft\MSSQLServer\MSSQLServer', 
    N'BackupDirectory';
GO