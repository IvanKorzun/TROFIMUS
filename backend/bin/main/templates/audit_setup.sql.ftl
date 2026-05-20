USE master;
GO

<#assign auditName = auditObjectName!"Lab_Security_Audit">

PRINT '--- STEP 1: SETTING UP SERVER AUDIT [${auditName}] ---';

IF EXISTS (SELECT * FROM sys.server_audits WHERE name = '${auditName}')
BEGIN
    ALTER SERVER AUDIT [${auditName}] WITH (STATE = OFF);
    DROP SERVER AUDIT [${auditName}];
END
GO

CREATE SERVER AUDIT [${auditName}]
TO FILE ( FILEPATH = '${backupPath!"/var/opt/mssql/backups/"}' );
GO

ALTER SERVER AUDIT [${auditName}] WITH (STATE = ON);
GO

USE [${dbName}];
GO

CREATE DATABASE AUDIT SPECIFICATION DbAuditSpec
FOR SERVER AUDIT [${auditName}]
ADD (INSERT, DELETE ON DATABASE::[${dbName}] BY public)
WITH (STATE = ON);
GO

PRINT '--- SUCCESS: Audit ${auditName} is active ---';