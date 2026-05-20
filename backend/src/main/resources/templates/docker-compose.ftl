services:
  sql-primary:
    image: mcr.microsoft.com/mssql/server:2022-latest
    platform: linux/amd64
    container_name: sql-primary
    user: "0:0"
    environment:
      - ACCEPT_EULA=Y
      - MSSQL_SA_PASSWORD=${saPassword}
      - MSSQL_PID=Developer
      - MSSQL_AGENT_ENABLED=True
    ports:
      - "${primaryPort}:1433"
    volumes:
      - sql-primary-data:/var/opt/mssql
      - ./backups:/var/opt/mssql/backups

  sql-secondary:
    image: mcr.microsoft.com/mssql/server:2022-latest
    platform: linux/amd64
    container_name: sql-secondary
    user: "0:0"
    environment:
      - ACCEPT_EULA=Y
      - MSSQL_SA_PASSWORD=${saPassword}
      - MSSQL_PID=Developer
      - MSSQL_AGENT_ENABLED=True
    ports:
      - "${secondaryPort}:1433"
    volumes:
      - sql-secondary-data:/var/opt/mssql
      - ./backups:/var/opt/mssql/backups

        # ДОБАВЬ ЭТОТ БЛОК В КОНЕЦ СЕКЦИИ SERVICES:
  mailhog:
    image: mailhog/mailhog:latest
    container_name: mailhog
    ports:
      - "8025:8025" # Для браузера
      - "1025:1025" # Для SQL Server
    networks:
      - default

networks:
  default:
    driver: bridge

volumes:
  sql-primary-data:
  sql-secondary-data:
