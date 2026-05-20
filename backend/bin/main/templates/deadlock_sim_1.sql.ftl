USE [${dbName}];
GO
BEGIN TRANSACTION;
    UPDATE dbo.TableA SET Val = 'Lock by Session 1' WHERE ID = 1;
    WAITFOR DELAY '00:00:05'; 
    UPDATE dbo.TableB SET Val = 'Session 1 conflict' WHERE ID = 1;
COMMIT;