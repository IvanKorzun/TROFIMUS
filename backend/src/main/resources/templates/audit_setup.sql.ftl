USE master;
GO

IF NOT EXISTS (SELECT * FROM sys.server_audits WHERE name = 'LabAudit')
BEGIN
    CREATE SERVER AUDIT [LabAudit] TO FILE ( FILEPATH = '/var/opt/mssql/backups/' );
    ALTER SERVER AUDIT [LabAudit] WITH (STATE = ON);
END
GO

USE [${dbName}];
GO

IF NOT EXISTS (SELECT * FROM sys.database_audit_specifications WHERE name = 'LabAuditSpec')
BEGIN
    CREATE DATABASE AUDIT SPECIFICATION [LabAuditSpec] FOR SERVER AUDIT [LabAudit]
    ADD (SELECT, INSERT, UPDATE, DELETE ON DATABASE::[${dbName}] BY [public]) WITH (STATE = ON);
END
GO
