<#assign tSize = (parameters.tempdbSize)!tempdbSize!"100MB">
<#assign tGrowth = (parameters.tempdbGrowth)!tempdbGrowth!"50MB">

USE master;
GO

PRINT '--- Configuring TEMPDB ---';

-- Изменяем размер и шаг прироста основного файла данных tempdb
ALTER DATABASE tempdb 
MODIFY FILE (NAME = tempdev, SIZE = ${tSize}, FILEGROWTH = ${tGrowth});
GO

-- Изменяем параметры лога tempdb
ALTER DATABASE tempdb 
MODIFY FILE (NAME = templog, SIZE = 20MB, FILEGROWTH = 10MB);
GO

PRINT 'TEMPDB parameters have been successfully updated: Size=${tSize}, Growth=${tGrowth}';