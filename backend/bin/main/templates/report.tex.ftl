\lbsection{Цель работы}
В ходе лабораторной работы необходимо:
\begin{itemize}
    <#list purposes as p>
    \item ${p}
    </#list>
\end{itemize}

\lbsection{Ход работы}

<#-- 1. ПОДГОТОВКА К РАБОТЕ (DOCKER) -->
<#assign dockerReport = taskReports?filter(r -> r.id == "task_docker_deploy")?first!>
<#if dockerReport?has_content>
\subsection{Подготовка к работе}

${dockerReport.description}

<#list dockerReport.execFiles as file>
\lstinputlisting[style=stp-lang, language=SQL]{${file}}
</#list>

Запуск контейнеров осуществляется командой \textit{docker-compose up -d}. 
Результат проверки конфигурации представлен на рисунке \ref{fig:docker_check}

<#list dockerReport.valFiles as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\caption{Результат проверки запуска контейнеров}
\label{fig:docker_check}
\end{figure}
</#list>
</#if>

<#-- 2. ОСТАЛЬНЫЕ ЗАДАЧИ -->
<#list taskReports?filter(r -> r.id != "task_docker_deploy") as report>
\subsection{${report.title}}

<#if report.description??>
${report.description}
</#if>

Для выполнения задачи был написан \textit{SQL}-скрипт, представленный в листинге кода ниже:
<#list report.execFiles as file>
\lstinputlisting[style=stp-lang, language=SQL]{${file}}
</#list>

<#if report.execImages?? && report.execImages?has_content>
\vspace{0.5cm}
Выполнение скрипта представлено на рисунке ниже:
<#list report.execImages as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\caption{Лог выполнения задачи: ${report.title}}
\label{fig:exec_${report.id}}
\end{figure}
</#list>
</#if>

\vspace{0.5cm}
Результат проверки скрипта представлен на рисунке ниже
<#list report.valFiles as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\caption{Результат валидации: ${report.title}}
\label{fig:val_${report.id}}
\end{figure}
</#list>
</#list>
