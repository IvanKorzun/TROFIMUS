USE[${dbName}];
GO
BEGIN TRANSACTION;
    UPDATE dbo.TableB SET Val = 'Lock by Session 2' WHERE ID = 1;
    WAITFOR DELAY '00:00:05'; 
    UPDATE dbo.TableA SET Val = 'Session 2 conflict' WHERE ID = 1;
COMMIT;