USE master;
GO

IF EXISTS (SELECT srv.name FROM sys.servers srv WHERE srv.server_id != 0 AND srv.name = N'${linkedServerName}')
BEGIN
    EXEC master.dbo.sp_dropserver @server=N'${linkedServerName}', @droplogins='droplogins'
END
GO

EXEC master.dbo.sp_addlinkedserver 
    @server = N'${linkedServerName}', 
    @srvproduct=N'', 
    @provider=N'MSOLEDBSQL', 
    @datasrc=N'${linkedServerIp}';
GO

EXEC master.dbo.sp_addlinkedsrvlogin 
    @rmtsrvname=N'${linkedServerName}',
    @useself=N'False',
    @locallogin=NULL,
    @rmtuser=N'sa',
    @rmtpassword=N'${saPassword}';
GO

EXEC master.dbo.sp_serveroption @server=N'${linkedServerName}', @optname=N'rpc', @optvalue=N'true';
EXEC master.dbo.sp_serveroption @server=N'${linkedServerName}', @optname=N'rpc out', @optvalue=N'true';
