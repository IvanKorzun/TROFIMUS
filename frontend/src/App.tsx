import { useState, useEffect } from "react";
import type { Task, Parameter, ConsoleOutput } from "./types";
import { useTerminal } from "./hooks/useTerminal";

import { TaskSelector } from "@/components/TaskSelector";
import { ConfigPanel } from "@/components/ConfigPanel";
import { TerminalView } from "@/components/TerminalView";
import { Toaster, toast } from "sonner";
import { Panel, PanelGroup, PanelResizeHandle } from "react-resizable-panels";
import { Database, Activity } from "lucide-react";

const API_BASE_URL = "/api";

export default function App() {
  // --- Состояния (Логика без изменений) ---
  const [isTasksLoading, setIsTasksLoading] = useState(true);
  const [studentGroup, setStudentGroup] = useState("320602");
  const [studentName, setStudentName] = useState("К. М. Лисова");
  const [teacherName, setTeacherName] = useState("Р. А. Шабанович");
  const [tasks, setTasks] = useState<Task[]>([]);
  const [selectedTaskIds, setSelectedTaskIds] = useState<Set<string>>(new Set());
  const [parameters, setParameters] = useState<Record<string, string>>({});
  const [executionLogs, setExecutionLogs] = useState<string[]>([]);
  const [validationLogs, setValidationLogs] = useState<string[]>([]);
  const [activeTab, setActiveTab] = useState<"execution" | "validation" | "console">("execution");
  const [consoleLogs, setConsoleLogs] = useState<ConsoleOutput[]>([]);
  const [consoleQuery, setConsoleQuery] = useState<string>("");
  const [consoleTarget, setConsoleTarget] = useState<"sql-primary" | "sql-secondary">("sql-primary");
  const [isConsoleExecuting, setIsConsoleExecuting] = useState(false);
  const [serverInfo, setServerInfo] = useState<string | null>(null);
  const [isFetchingServerInfo, setIsFetchingServerInfo] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [isValidating, setIsValidating] = useState(false);
  const [isContainersRunning, setIsContainersRunning] = useState(false);
  const [verbose, setVerbose] = useState(false);
  const [downloadFormat, setDownloadFormat] = useState<"zip" | "pdf">("pdf");
  const [progress, setProgress] = useState(0);
  const [isAnyTaskExecuted, setIsAnyTaskExecuted] = useState(false);
  const [executedTaskIds, setExecutedTaskIds] = useState<Set<string>>(new Set());
  const [taskExecutionLogs] = useState<Record<string, string>>({});
  const [validationStatus, setValidationStatus] = useState<Record<string, "idle" | "loading" | "success" | "error">>({});

  const { terminalRef, scrollToBottom, handleScroll, autoScroll, setAutoScroll } = useTerminal();

  // --- Эффекты ---
  useEffect(() => {
    setIsTasksLoading(true);
    fetch(`${API_BASE_URL}/tasks`)
      .then((res) => res.json())
      .then((data: Task[]) => { setTasks(data); setIsTasksLoading(false); })
      .catch(() => { toast.error("Ошибка синхронизации"); setIsTasksLoading(false); });
  }, []);

  useEffect(() => { scrollToBottom(); }, [executionLogs, validationLogs, activeTab, scrollToBottom]);

  useEffect(() => {
    if (activeTab !== "console" || !isContainersRunning) { setServerInfo(null); return; }
    let isMounted = true; setIsFetchingServerInfo(true);
    fetch(`${API_BASE_URL}/server-info`, {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ targetContainer: consoleTarget, parameters }),
    })
      .then((res) => res.json())
      .then((data) => { if (isMounted) { setServerInfo(data.serverName || "Не активен"); setIsFetchingServerInfo(false); } })
      .catch(() => { if (isMounted) { setServerInfo("Ошибка"); setIsFetchingServerInfo(false); } });
    return () => { isMounted = false; };
  }, [activeTab, consoleTarget, isContainersRunning, parameters]);

  // --- Обработчики ---
  const handleTaskToggle = (taskId: string, checked: boolean) => {
    const newSelected = new Set(selectedTaskIds);
    if (checked) {
      newSelected.add(taskId);
      const addD = (id: string) => tasks.find(t => t.id === id)?.dependencies.forEach(d => { if (!newSelected.has(d)) { newSelected.add(d); addD(d); } });
      addD(taskId);
    } else {
      newSelected.delete(taskId);
      const remD = (id: string) => tasks.forEach(t => { if (t.dependencies.includes(id) && newSelected.has(t.id)) { newSelected.delete(t.id); remD(t.id); } });
      remD(taskId);
    }
    setSelectedTaskIds(newSelected);
  };

  const handleLabToggle = (labId: number, selectAll: boolean) => {
    const newSelected = new Set(selectedTaskIds);
    const labTasks = tasks.filter((t) => t.labId === labId);
    if (selectAll) {
      labTasks.forEach((task) => {
        newSelected.add(task.id);
        const addD = (id: string) => tasks.find(x => x.id === id)?.dependencies.forEach(d => { if(!newSelected.has(d)) { newSelected.add(d); addD(d); }});
        addD(task.id);
      });
    } else {
      labTasks.forEach((task) => {
        newSelected.delete(task.id);
        const remD = (id: string) => tasks.forEach(t => { if(t.dependencies.includes(id) && newSelected.has(t.id)) { newSelected.delete(t.id); remD(t.id); }});
        remD(task.id);
      });
    }
    setSelectedTaskIds(newSelected);
  };

  const handleResetAll = () => {
    setSelectedTaskIds(new Set()); setParameters({}); setExecutionLogs([]); setValidationLogs([]);
    setConsoleLogs([]); setConsoleQuery(""); setValidationStatus({}); setProgress(0);
    toast.info("Очищено");
  };

  const handleParameterChange = (name: string, value: string) => { setParameters((prev) => ({ ...prev, [name]: value })); };

// --- Исправленный расчет параметров (убирает ошибки acc и existing) ---
  const requiredParams = Array.from(selectedTaskIds).reduce((acc: Parameter[], taskId: string) => {
    const task = tasks.find((t) => t.id === taskId);
    if (task) {
      task.requiredParameters.forEach((param) => {
        if (!acc.find((p) => p.name === param.name)) {
          acc.push(param);
          if (param.defaultValue && parameters[param.name] === undefined) {
            setParameters((prev) => ({ ...prev, [param.name]: param.defaultValue! }));
          }
        }
      });
    }

    // ХАК: Добавляем поля вручную, если выбраны задачи из определенных лаб
    const selectedArray = Array.from(selectedTaskIds);
    const isLab3 = selectedArray.some(id => id.includes("task_audit") || id.includes("task_roles") || id.includes("task_tde"));
    const isLab6 = selectedArray.some(id => id.includes("task_agent_jobs") || id.includes("task_checkdb") || id.includes("task_index_maintenance"));

    if (isLab3) {
      const lab3Extras = [
        { name: "auditName", type: "string", label: "Имя объекта аудита", defaultValue: "Lab_Security_Audit" },
        { name: "devRoleName", type: "string", label: "Имя роли разработчиков", defaultValue: "Developer_Role" },
        { name: "devUserCount", type: "number", label: "Кол-во пользователей DEV", defaultValue: "5" },
        // --- НОВЫЕ ПОЛЯ ДЛЯ ЛОГИНОВ И ПАРОЛЕЙ ---
        { name: "userPrefix", type: "string", label: "Префикс логинов (имя)", defaultValue: "User_" },
        { name: "userPassword", type: "password", label: "Общий пароль пользователей", defaultValue: "DevUser_Pass2026!" },
        // ---------------------------------------
        { name: "tdeCertName", type: "string", label: "Имя сертификата TDE", defaultValue: "TDE_Protector_Cert" }
      ];
      lab3Extras.forEach(p => {
        if (!acc.find((x: any) => x.name === p.name)) acc.push(p as any);
      });
    }

    if (isLab6) {
       // ... блок Лабы 6 (оставляй как был) ...
    }

    if (isLab6) {
      const lab6Extras = [
        { name: "jobIntegrityName", type: "string", label: "Имя задачи CheckDB", defaultValue: "DB_Weekly_Integrity_Check" },
        { name: "jobReindexName", type: "string", label: "Имя задачи Reindex", defaultValue: "DB_Daily_Index_Optimize" },
        { name: "jobStartTime", type: "string", label: "Время запуска (ЧЧММСС)", defaultValue: "030000" }
      ];
      lab6Extras.forEach(p => {
        if (!acc.find((x: any) => x.name === p.name)) acc.push(p as any);
      });
    }

    // ХАК ДЛЯ ЛАБЫ 7 (Почта и Алерты)
    const isLab7Selected = selectedArray.some(id => id.includes("task_db_mail") || id.includes("task_agent_alerts"));
    
    if (isLab7Selected) {
      const lab7Extras = [
        { name: "mailServer", type: "string", label: "SMTP Сервер (Docker)", defaultValue: "mailhog" },
        { name: "mailPort", type: "number", label: "SMTP Порт (внутренний)", defaultValue: "1025" },
        { name: "mailProfileName", type: "string", label: "Имя профиля почты", defaultValue: "Admin_Notifications" },
        { name: "adminEmail", type: "string", label: "Email администратора", defaultValue: "dba_lisova@bsuir.by" }
      ];
      lab7Extras.forEach(p => {
        if (!acc.find((x: any) => x.name === p.name)) acc.push(p as any);
      });
    }

    return acc;
  }, []);

  const selectedArray = Array.from(selectedTaskIds);
  const selectedLabsRaw = selectedArray
    .map(id => tasks.find(t => t.id === id)?.labId)
    .filter((labId): labId is number => labId !== undefined && labId !== 8);
  const uniqueLabs = [...new Set(selectedLabsRaw)].sort((a, b) => a - b);


  const handleExecute = async () => {
    if (selectedTaskIds.size === 0) return;
    setIsExecuting(true); setProgress(5); setActiveTab("execution"); setAutoScroll(true);
    try {
      const res = await fetch(`${API_BASE_URL}/execute-stream`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ taskIds: Array.from(selectedTaskIds), parameters, verbose, alreadyExecutedTaskIds: Array.from(executedTaskIds) }),
      });
      if (!res.body) return;
      const reader = res.body.getReader(); const decoder = new TextDecoder();
      while (true) {
        const { value, done } = await reader.read(); if (done) break;
        decoder.decode(value).split("\n\n").forEach(line => {
          if (line.startsWith("data: ")) {
            const data = JSON.parse(line.substring(6));
            if (data === "DONE") {
              setIsExecuting(false); setProgress(100);
              setExecutedTaskIds(p => new Set([...Array.from(p), ...Array.from(selectedTaskIds)]));
              toast.success("Завершено");
              setTimeout(() => setProgress(0), 3000);
            } else setExecutionLogs(p => [...p, data]);
          }
        });
      }
    } catch (e) { setIsExecuting(false); } finally { setIsContainersRunning(true); }
  };

  const handleTeardown = async () => {
    setIsExecuting(true); setProgress(10); setActiveTab("execution");
    try {
      const res = await fetch(`${API_BASE_URL}/down-stream`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ taskIds: [], parameters, verbose }),
      });
      setIsAnyTaskExecuted(false); setExecutedTaskIds(new Set());
      if (!res.body) return;
      const reader = res.body.getReader(); const decoder = new TextDecoder();
      while (true) {
        const { value, done } = await reader.read(); if (done) break;
        decoder.decode(value).split("\n\n").forEach(line => {
          if (line.startsWith("data: ")) {
            const data = JSON.parse(line.substring(6));
            if (data === "DONE") { setIsExecuting(false); setProgress(100); toast.success("Очищено"); }
            else setExecutionLogs(p => [...p, data]);
          }
        });
      }
    } catch (e) { setIsExecuting(false); } finally { setIsContainersRunning(false); }
  };

  const handleValidate = async () => {
    if (selectedTaskIds.size === 0) return;
    setIsValidating(true); setActiveTab("validation");
    const newStatus = { ...validationStatus };
    selectedTaskIds.forEach(id => newStatus[id] = "loading");
    setValidationStatus(newStatus);
    try {
      const res = await fetch(`${API_BASE_URL}/validate`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ taskIds: Array.from(selectedTaskIds), parameters, verbose }),
      });
      const results = await res.json();
      const updatedStatus = { ...newStatus };
      results.forEach((r: any) => {
        updatedStatus[r.taskId] = r.status;
        setValidationLogs(p => [...p, `[AUDIT] ${r.taskId}: ${r.status.toUpperCase()}`]);
      });
      setValidationStatus(updatedStatus);
    } catch (e) { toast.error("Ошибка"); } finally { setIsValidating(false); }
  };

  const handleDownloadReport = async () => {
    try {
      const res = await fetch(`${API_BASE_URL}/generate-zip`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ taskIds: Array.from(selectedTaskIds), parameters: { ...parameters, studentGroup, studentName, teacherName }, format: downloadFormat, taskLogs: taskExecutionLogs }),
      });
      const blob = await res.blob(); const a = document.createElement("a");
      a.href = URL.createObjectURL(blob); a.download = 'Report.pdf'; a.click();
    } catch (e) { toast.error("Ошибка"); }
  };

  const handleDownloadSingleFile = async (fn: string) => {
    const res = await fetch(`${API_BASE_URL}/download-file`, {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ fileName: fn, parameters: { ...parameters, studentGroup, studentName, teacherName } }),
    });
    const b = await res.blob(); const a = document.createElement("a"); a.href = URL.createObjectURL(b); a.download = fn; a.click();
  };

  const handleDownloadLab = async (labId: number) => {
    try {
      const res = await fetch(`${API_BASE_URL}/download-lab/${labId}?${new URLSearchParams(parameters).toString()}`);
      if (!res.ok) {
        const err = await res.text();
        toast.error("Ошибка: " + err);
        return;
      }
      const blob = await res.blob();
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = `lab${labId}_ssms_scripts.zip`;
      a.click();
      toast.success(`Скачаны скрипты лабы ${labId}`);
    } catch (e) { 
      toast.error("Ошибка скачивания"); 
    }
  };

  const handleConsoleExecute = async () => {
    setIsConsoleExecuting(true);
    setConsoleLogs(p => [...p, { type: "text", content: `\n> EXEC @ ${consoleTarget}` }]);
    try {
      const res = await fetch(`${API_BASE_URL}/console-stream`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ targetContainer: consoleTarget, sql: consoleQuery, parameters }),
      });
      if (!res.body) return;
      const reader = res.body.getReader(); const decoder = new TextDecoder();
      while (true) {
        const { value, done } = await reader.read(); if (done) break;
        decoder.decode(value).split("\n\n").forEach(line => {
          if (line.startsWith("data: ")) setConsoleLogs(p => [...p, JSON.parse(line.substring(6))]);
        });
      }
    } catch (e) { toast.error("Ошибка SQL"); } finally { setIsConsoleExecuting(false); }
  };

  return (
    <div className="h-screen bg-[#06080f] text-zinc-100 flex flex-col font-sans overflow-hidden">
      <Toaster theme="dark" position="bottom-right" richColors />

      {/* ФИКСИРОВАННЫЙ ХЕДЕР */}
      <header className="flex items-center justify-between px-6 py-3 border-b border-white/5 bg-zinc-900/40 backdrop-blur-md shrink-0">
        <div className="flex items-center gap-6">
          <div className="flex items-center gap-2">
            <div className="p-1.5 bg-amber-500/10 rounded-lg border border-amber-500/20">
              <Database className="w-4 h-4 text-amber-500" />
            </div>
            <h1 className="text-lg font-black tracking-tighter text-white uppercase italic">
              SQL <span className="text-amber-500 not-italic">FORGE</span>
            </h1>
          </div>
          
          <div className="hidden md:flex items-center gap-4 border-l border-white/10 pl-6">
            <div className="flex items-center gap-2 text-[10px] text-zinc-500 font-bold uppercase tracking-wider">
                <Activity className="w-3 h-3 text-emerald-500" /> Статус: Online
            </div>
          </div>
        </div>
      </header>

      {/* ОСНОВНАЯ ОБЛАСТЬ */}
      <main className="flex-grow min-h-0 p-4 overflow-hidden">
        <PanelGroup direction="horizontal" className="h-full gap-4">
          
          {/* ЛЕВАЯ ЧАСТЬ (РАБОЧАЯ ЗОНА СО СКРОЛЛОМ) */}
          <Panel defaultSize={75} minSize={50}>
            {/* Добавляем overflow-y-auto сюда, чтобы эта колонка могла листаться вниз */}
            <div className="h-full flex flex-col gap-4 overflow-y-auto custom-scrollbar pr-2">
              <ConfigPanel
                requiredParams={requiredParams}
                parameters={parameters}
                onParameterChange={handleParameterChange}
                downloadFormat={downloadFormat}
                setDownloadFormat={setDownloadFormat}
                studentGroup={studentGroup}
                setStudentGroup={setStudentGroup}
                studentName={studentName}
                setStudentName={setStudentName}
                teacherName={teacherName}
                setTeacherName={setTeacherName}
                verbose={verbose}
                setVerbose={setVerbose}
                isExecuting={isExecuting}
                isValidating={isValidating}
                isContainersRunning={isContainersRunning}
                hasSelectedTasks={selectedTaskIds.size > 0}
                isAnyTaskExecuted={isAnyTaskExecuted}
                validationStatus={validationStatus}
                selectedTaskIds={selectedTaskIds}
                progress={progress}
                onExecute={handleExecute}
                onValidate={handleValidate}
                onTeardown={handleTeardown}
                onDownload={handleDownloadReport}
                onDownloadLab={handleDownloadLab}
                selectedLabs={uniqueLabs}
                onReset={handleResetAll}
              />
              
              {/* Терминал - сделаем его фиксированным снизу или разрешим ему растягиваться */}
              <div className="min-h-[400px] shrink-0 pb-4">
                <TerminalView
                  executionLogs={executionLogs}
                  validationLogs={validationLogs}
                  consoleLogs={consoleLogs}
                  consoleQuery={consoleQuery}
                  setConsoleQuery={setConsoleQuery}
                  consoleTarget={consoleTarget}
                  setConsoleTarget={setConsoleTarget}
                  isConsoleExecuting={isConsoleExecuting}
                  onExecuteConsole={handleConsoleExecute}
                  onClearConsole={() => setConsoleLogs([])}
                  activeTab={activeTab}
                  onTabChange={(tab) => setActiveTab(tab)}
                  isExecuting={isExecuting}
                  terminalRef={terminalRef}
                  autoScroll={autoScroll}
                  onScroll={handleScroll}
                  onScrollToBottom={() => { setAutoScroll(true); scrollToBottom(); }}
                  onClearExecution={() => setExecutionLogs([])}
                  onClearValidation={() => setValidationLogs([])}
                  onFileDownload={handleDownloadSingleFile}
                  serverInfo={serverInfo}
                  isFetchingServerInfo={isFetchingServerInfo}
                />
              </div>
            </div>
          </Panel>

          <PanelResizeHandle className="w-1 bg-white/5 hover:bg-amber-500/20 rounded-full transition-all" />

          {/* ПРАВАЯ ЧАСТЬ (ИНФОРМАЦИЯ) */}
          <Panel defaultSize={25} minSize={15}>
            <div className="h-full bg-zinc-900/30 backdrop-blur-md rounded-[1.5rem] border border-white/5 shadow-2xl overflow-hidden">
              <TaskSelector
                tasks={tasks}
                isLoading={isTasksLoading}
                selectedTaskIds={selectedTaskIds}
                validationStatus={validationStatus}
                onTaskToggle={handleTaskToggle}
                onLabToggle={handleLabToggle}
                onDownloadLab={handleDownloadLab}
              />
            </div>
          </Panel>

        </PanelGroup>
      </main>
    </div>
  );
}