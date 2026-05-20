-- Скрипт для проверки алерта
USE master;
GO

-- Вызов ошибки с записью в лог (WITHOUT LOG алерт не сработает)
-- Severity 16, State 1
RAISERROR(${alertErrorNumber}, 16, 1) WITH LOG;
GO

PRINT 'Ошибка ${alertErrorNumber} была вызвана. Проверьте msdb.dbo.sysalerts (column last_occurrence_date).';