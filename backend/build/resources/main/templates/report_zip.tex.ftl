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

<#if dockerReport.execImages?? && dockerReport.execImages?has_content>
\vspace{0.5cm}
\textbf{Лог выполнения:}
<#list dockerReport.execImages as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\end{figure}
</#list>
</#if>

Запуск контейнеров осуществляется командой \textit{docker-compose up -d}. 
Результат проверки конфигурации:

<#list dockerReport.valFiles as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\end{figure}
</#list>
</#if>

<#-- 2. ОСТАЛЬНЫЕ ЗАДАЧИ -->
<#list taskReports?filter(r -> r.id != "task_docker_deploy") as report>
\subsection{${report.title}}

<#if report.description??>
${report.description}
</#if>

\textbf{Выполнение скриптов:}
<#list report.execFiles as file>
\lstinputlisting[style=stp-lang, language=SQL]{${file}}
</#list>

<#if report.execImages?? && report.execImages?has_content>
\vspace{0.5cm}
\textbf{Лог выполнения:}
<#list report.execImages as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\end{figure}
</#list>
</#if>

\vspace{0.5cm}
\textbf{Результат проверки:}
<#list report.valFiles as imgPath>
\begin{figure}[H]
\centering
\includegraphics[width=\linewidth]{${imgPath}}
\end{figure}
</#list>
</#list>
