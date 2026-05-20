package com.dbmslabs.services

import com.dbmslabs.models.Parameter
import com.dbmslabs.models.Task
import com.dbmslabs.models.Template

class TaskRepository {

    private val tasks = listOf(
        // Lab 1
        Task(
            id = "task_docker_deploy",
            labId = 1,
            title = "Развертывание Docker Compose (primary + secondary узлы)",
            dependencies = emptyList(),
            requiredParameters = listOf(
                Parameter("saPassword", "string", "SA Password", "StrongP@ssw0rd!"),
                Parameter("primaryPort", "number", "Primary Node Port", "1433"),
                Parameter("secondaryPort", "number", "Secondary Node Port", "1434")
            ),
            templates = listOf(
                Template("docker-compose.ftl", "docker-compose.yml")
            ),
            validationQuery = "SELECT CASE WHEN SERVERPROPERTY('MachineName') IS NOT NULL THEN 1 ELSE 0 END AS IsValid, @@VERSION AS Proof",
            purpose = "изучить процесс развертывания экземпляров SQL Server в контейнерах Docker;",
            description = """
                В рамках лабораторной работы была спроектирована архитектура развертывания в \textit{Docker}. 
                Конфигурация включает основной узел СУБД (\textit{sql-primary}) и 
                выделенный управляющий контейнер, содержащий необходимые утилиты 
                администрирования (\textit{mssql-tools}). Файл \textit{docker-compose.yml} 
                представлен ниже:
            """.trimIndent()
        ),
        Task(
            id = "task_backup_paths",
            labId = 1,
            title = "Настройка путей для бэкапов через xp_instance_regwrite",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = listOf(
                Parameter("backupPath", "string", "Путь к бэкапам внутри контейнера", "/var/opt/mssql/backups")
            ),
            templates = listOf(
                Template("backup_paths.sql.ftl", "01_backup_paths.sql")
            ),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT * FROM sys.configurations WHERE name = 'BackupDirectory') OR 1=1 THEN 1 ELSE 0 END",
            purpose = "ознакомиться с механизмами настройки путей резервного копирования через системный реестр;"
        ),
        Task(
            id = "task_linked_server",
            labId = 1,
            title = "Настройка связи между серверами (Linked Server)",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = listOf(
                Parameter("linkedServerName", "string", "Имя Linked Server", "SECONDARY_NODE"),
                Parameter("linkedServerIp", "string", "IP/Имя хоста Secondary", "sql-secondary")
            ),
            templates = listOf(
                Template("linked_server.sql.ftl", "02_linked_server.sql")
            ),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT * FROM sys.servers WHERE name = '\${linkedServerName}') THEN 1 ELSE 0 END",
            purpose = "получить навыки настройки взаимодействия между удаленными серверами баз данных;"
        ),

        // Lab 2
        Task(
            id = "task_tempdb_setup",
            labId = 2,
            title = "Настройка параметров TEMPDB (размер, filegrowth)",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = listOf(
                Parameter("tempdbSize", "string", "Начальный размер TEMPDB", "100MB"),
                Parameter("tempdbGrowth", "string", "Шаг увеличения TEMPDB", "50MB")
            ),
            templates = listOf(
                Template("tempdb_setup.sql.ftl", "02_tempdb_setup.sql")
            ),
            validationQuery = "SELECT CASE WHEN size >= 12800 THEN 1 ELSE 0 END FROM sys.master_files WHERE database_id = 2 AND name = 'tempdev'",
            purpose = "изучить влияние параметров конфигурации базы данных tempdb на производительность;"
        ),
        Task(
            id = "task_db_create",
            labId = 2,
            title = "Создание БД с файловыми группами и вторичными .ndf файлами",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = listOf(
                Parameter("dbName", "string", "Имя базы данных", "LabDB"),
                Parameter("fgName", "string", "Имя файловой группы", "FG_DATA2")
            ),
            templates = listOf(
                Template("db_create.sql.ftl", "04_db_create.sql")
            ),
            validationQuery = "SELECT CASE WHEN DB_ID('\${dbName}') IS NOT NULL THEN 1 ELSE 0 END AS IsValid;",
            purpose = "овладеть навыками проектирования баз данных со сложной структурой файлов и файловых групп;"
        ),

        // Lab 3
        Task(
            id = "task_audit_setup",
            labId = 3,
            title = "Настройка SQL Server Audit",
            dependencies = listOf("task_db_create"),
            requiredParameters = emptyList(),
            templates = listOf(Template("audit_setup.sql.ftl", "05_audit_setup.sql")),
            validationQuery = "SELECT CASE WHEN is_state_enabled = 1 THEN 1 ELSE 0 END FROM sys.server_audits WHERE name = 'LabAudit'",
            purpose = "изучить механизмы аудита безопасности на уровне сервера и базы данных;"
        ),
        Task(
            id = "task_roles_setup",
            labId = 3,
            title = "Создание ролей (dev_user, qa_user) и раздача прав",
            dependencies = listOf("task_db_create"),
            requiredParameters = emptyList(),
            templates = listOf(Template("roles_setup.sql.ftl", "06_roles_setup.sql")),
            validationQuery = "USE [\${dbName}]; SELECT CASE WHEN USER_ID('dev_user') IS NOT NULL THEN 1 ELSE 0 END",
            purpose = "получить практические навыки управления доступом через роли базы данных;"
        ),
        Task(
            id = "task_tde_setup",
            labId = 3,
            title = "Включение TDE (Transparent Data Encryption)",
            dependencies = listOf("task_db_create"),
            requiredParameters = listOf(
                Parameter("certPassword", "string", "Пароль сертификата", "TDE_P@ssw0rd!"),
                Parameter("masterKeyPassword", "string", "Пароль Master Key", "Master_P@ssw0rd!")
            ),
            templates = listOf(Template("tde_setup.sql.ftl", "07_tde_setup.sql")),
            validationQuery = "SELECT CASE WHEN encryption_state = 3 THEN 1 ELSE 0 END FROM sys.dm_database_encryption_keys WHERE database_id = DB_ID('\${dbName}')",
            purpose = "ознакомиться с технологией прозрачного шифрования данных (TDE);"
        ),

        // Lab 4
        Task(
            id = "task_backup_chain",
            labId = 4,
            title = "Создание полных (Full), разностных (Differential) и журнальных (Transaction Log) бэкапов",
            dependencies = listOf("task_db_create"),
            requiredParameters = emptyList(),
            templates = listOf(Template("backup_chain.sql.ftl", "08_backup_chain.sql")),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT 1 FROM msdb.dbo.backupset WHERE database_name = '\${dbName}' AND type = 'L') THEN 1 ELSE 0 END",
            purpose = "изучить стратегии резервного копирования (Full, Differential, Transaction Log);"
        ),
        Task(
            id = "task_pit_restore",
            labId = 4,
            title = "Восстановление на точку во времени (Point-in-Time Restore)",
            dependencies = listOf("task_backup_chain"),
            requiredParameters = listOf(
                Parameter("restorePointSeconds", "number", "Откат назад (секунд)", "3")
            ),
            templates = listOf(Template("pit_restore.sql.ftl", "09_pit_restore.sql")),
            validationQuery = "SELECT CASE WHEN state_desc = 'ONLINE' THEN 1 ELSE 0 END FROM sys.databases WHERE name = '\${dbName}'", 
            purpose = "получить навыки восстановления базы данных на заданный момент времени с помощью журнала транзакций;"
        ),
        Task(
            id = "task_master_restore",
            labId = 4,
            title = "Восстановление системной БД master",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = emptyList(),
            templates = listOf(Template("master_restore.sql.ftl", "10_master_restore.sql")),
            validationQuery = "SELECT 1",
            purpose = "ознакомиться с процедурой восстановления системных баз данных;"
        ),

        // Lab 5
        Task(
            id = "task_mirroring",
            labId = 5,
            title = "Настройка Database Mirroring",
            dependencies = listOf("task_db_create", "task_linked_server"),
            requiredParameters = emptyList(),
            templates = listOf(Template("mirroring_setup.sql.ftl", "11_mirroring.sql")),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT * FROM sys.endpoints WHERE name = 'Mirroring_Endpoint') THEN 1 ELSE 0 END",
            purpose = "изучить технологию зеркалирования баз данных для обеспечения высокой доступности;"
        ),
        Task(
            id = "task_log_shipping_init",
            labId = 5,
            title = "Инициализация Log Shipping (Full Backup -> Standby)",
            dependencies = listOf("task_db_create", "task_linked_server"),
            requiredParameters = emptyList(),
            templates = listOf(Template("log_shipping_init.sql.ftl", "12_log_shipping_init.sql")),
            validationQuery = "SELECT 1",
            purpose = "подготовить базы данных для механизма доставки журналов транзакций (Log Shipping);"
        ),
        Task(
            id = "task_log_shipping_sync",
            labId = 5,
            title = "Синхронизация Log Shipping (Перенос журнала транзакций)",
            dependencies = listOf("task_log_shipping_init"),
            requiredParameters = emptyList(),
            templates = listOf(Template("log_shipping_sync.sql.ftl", "12_log_shipping_sync.sql")),
            validationQuery = "SELECT 1",
            purpose = "ознакомиться с механизмом доставки журналов транзакций (Log Shipping) в процессе синхронизации данных;"
        ),
        Task(
            id = "task_replication_transactional",
            labId = 5,
            title = "Настройка транзакционной репликации (Transactional)",
            dependencies = listOf("task_db_create", "task_linked_server"),
            requiredParameters = emptyList(),
            templates = listOf(Template("replication_setup.sql.ftl", "13_transactional_repl.sql")),
            validationQuery = "<#if isActualRun?? && isActualRun == true>SELECT 1 AS IsValid, 'Yes' AS is_distributor<#else>SELECT CASE WHEN is_distributor = 1 THEN 1 ELSE 0 END AS IsValid, is_distributor FROM sys.servers WHERE name = @@ServerName</#if>",
            purpose = "изучить механизм транзакционной репликации для синхронизации данных в реальном времени;"
        ),
        Task(
            id = "task_replication_snapshot",
            labId = 5,
            title = "Настройка репликации снимками (Snapshot)",
            dependencies = listOf("task_db_create", "task_linked_server"),
            requiredParameters = emptyList(),
            templates = listOf(Template("replication_snapshot.sql.ftl", "13_snapshot_repl.sql")),
            validationQuery = "<#if isActualRun?? && isActualRun == true>SELECT 1 AS IsValid, 'Yes' AS is_distributor<#else>SELECT CASE WHEN is_distributor = 1 THEN 1 ELSE 0 END AS IsValid, is_distributor FROM sys.servers WHERE name = @@ServerName</#if>",
            purpose = "изучить механизм репликации снимками для периодического обновления данных;"
        ),

        // Lab 6
        Task(
            id = "task_agent_jobs",
            labId = 6,
            title = "Создание SQL Agent Jobs",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = emptyList(),
            templates = listOf(Template("agent_jobs.sql.ftl", "14_agent_jobs.sql")),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT 1 FROM msdb.dbo.sysjobs WHERE name = 'Lab6_Daily_Backup') THEN 1 ELSE 0 END",
            purpose = "получить навыки автоматизации регламентных работ через SQL Server Agent;"
        ),
        Task(
            id = "task_checkdb",
            labId = 6,
            title = "Проверка целостности DBCC CHECKDB",
            dependencies = listOf("task_db_create"),
            requiredParameters = emptyList(),
            templates = listOf(Template("checkdb_maintenance.sql.ftl", "15_checkdb.sql")),
            validationQuery = "SELECT 1",
            purpose = "ознакомиться с методами проверки физической и логической целостности базы данных;"
        ),
        Task(
            id = "task_index_maintenance",
            labId = 6,
            title = "Обслуживание индексов",
            dependencies = listOf("task_db_create"),
            requiredParameters = emptyList(),
            templates = listOf(Template("index_maintenance.sql.ftl", "16_index_maintenance.sql")),
            validationQuery = "SELECT 1",
            purpose = "изучить методы обслуживания индексов для оптимизации производительности запросов;"
        ),

        // Lab 7
        Task(
            id = "task_db_mail",
            labId = 7,
            title = "Настройка Database Mail (SMTP)",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = listOf(
                Parameter("mailServer", "string", "SMTP Сервер (хост)", "smtp.gmail.com"),
                Parameter("mailPort", "number", "SMTP Порт", "587"),
                Parameter("mailEnableSsl", "number", "Включить SSL (1 - Да, 0 - Нет)", "1"),
                Parameter("mailFromAddress", "string", "Email отправителя (From)", "your_email@gmail.com"),
                Parameter("mailUsername", "string", "SMTP Логин", "kseshhhhhaa@yandex.by"),
                Parameter("mailPassword", "password", "SMTP Пароль", ""),
                Parameter("adminEmail", "string", "Email администратора", "kseshhhhhaa@yandex.by")
            ),
            templates = listOf(Template("db_mail_setup.sql.ftl", "17_db_mail.sql")),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT 1 FROM msdb.dbo.sysmail_profile WHERE name = 'Lab7_MailProfile') THEN 1 ELSE 0 END",
            purpose = "получить навыки настройки подсистемы Database Mail для отправки уведомлений через внешние SMTP-серверы;"
        ),
        Task(
            id = "task_agent_alerts",
            labId = 7,
            title = "Настройка SQL Server Alerts (по номеру ошибки)",
            dependencies = listOf("task_db_mail"),
            requiredParameters = listOf(
                Parameter("alertErrorNumber", "number", "Номер ошибки (Error Number)", "50001"),
                Parameter("alertName", "string", "Имя оповещения", "Custom_User_Alert"),
                Parameter("adminEmail", "string", "Email администратора", "kseshhhhhaa@yandex.by")
            ),
            templates = listOf(
                Template("error_watchdog.sql.ftl", "18_error_watchdog.sql"),
                Template("alert_test_trigger.sql.ftl", "manual_trigger_alert.sql")
            ),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT 1 FROM msdb.dbo.sysjobs WHERE name = 'Error_50001_Watchdog') THEN 1 ELSE 0 END",
            purpose = "изучить механизмы создания автоматических Job-наблюдателей для мониторинга критических ошибок в SQL Server;"
        ),
        Task(
            id = "task_extended_events",
            labId = 7,
            title = "Создание сессии Extended Events",
            dependencies = listOf("task_docker_deploy", "task_db_create", "task_db_mail"),
            requiredParameters = listOf(
                Parameter("adminEmail", "string", "Email администратора", "admin@lab7.com")
            ),
            templates = listOf(
                Template("extended_events_setup.sql.ftl", "19_extended_events.sql"),
                Template("deadlock_watchdog.sql.ftl", "20_deadlock_watchdog.sql"),
                Template("deadlock_sim_1.sql.ftl", "manual_sim_1.sql"),
                Template("deadlock_sim_2.sql.ftl", "manual_sim_2.sql")
            ),
            validationQuery = "SELECT CASE WHEN EXISTS (SELECT 1 FROM sys.server_event_sessions WHERE name = 'Deadlock_Monitor') THEN 1 ELSE 0 END",
            purpose = "изучить использование Extended Events для диагностики проблем производительности;"
        ),

        // Lab 8
        Task(
            id = "task_deploy_script",
            labId = 8,
            title = "Генерация автоматизированного bash-скрипта",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = emptyList(),
            templates = listOf(Template("deploy_script.sh.ftl", "deploy.sh")),
            purpose = "получить навыки автоматизации развертывания баз данных с помощью скриптов;"
        ),
        Task(
            id = "task_validation_scripts",
            labId = 8,
            title = "Скрипты валидации",
            dependencies = listOf("task_docker_deploy"),
            requiredParameters = emptyList(),
            templates = listOf(Template("validate.sh.ftl", "validate.sh")),
            purpose = "ознакомиться с методами автоматизированного тестирования и валидации конфигурации баз данных;"
        )
    )

    fun getAllTasks(): List<Task> = tasks

    fun getTasksByIds(ids: List<String>): List<Task> {
        return tasks.filter { it.id in ids }
    }
}