USE master;
GO

ALTER DATABASE tempdb 
MODIFY FILE (NAME = tempdev, SIZE = ${tempdbSize}, FILEGROWTH = ${tempdbGrowth});
GO

ALTER DATABASE tempdb 
MODIFY FILE (NAME = templog, SIZE = ${tempdbSize}, FILEGROWTH = ${tempdbGrowth});
GO
