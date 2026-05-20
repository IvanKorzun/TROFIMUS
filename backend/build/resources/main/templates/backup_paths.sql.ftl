USE master;
GO

EXEC xp_instance_regwrite 
    N'HKEY_LOCAL_MACHINE', 
    N'Software\Microsoft\MSSQLServer\MSSQLServer', 
    N'BackupDirectory', 
    REG_SZ, 
    N'${backupPath!"/var/opt/mssql/backups"}';
GO
