import type { RefObject } from "react";
import {
  Terminal,
  Copy,
  ArrowDownToLine,
  CheckSquare,
  Play,
  Loader2,
  Eraser,
  Code2
} from "lucide-react";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Tabs, TabsList, TabsTrigger, TabsContent } from "@/components/ui/tabs";
import { toast } from "sonner";
import type { ConsoleOutput } from "../types";

interface TerminalViewProps {
  executionLogs: string[];
  validationLogs: string[];
  consoleLogs: ConsoleOutput[];
  consoleQuery: string;
  setConsoleQuery: (query: string) => void;
  consoleTarget: "sql-primary" | "sql-secondary";
  setConsoleTarget: (target: "sql-primary" | "sql-secondary") => void;
  isConsoleExecuting: boolean;
  onExecuteConsole: () => void;
  onClearConsole: () => void;
  activeTab: "execution" | "validation" | "console";
  onTabChange: (tab: "execution" | "validation" | "console") => void;
  isExecuting: boolean;
  terminalRef: RefObject<HTMLDivElement>;
  autoScroll: boolean;
  onScroll: () => void;
  onScrollToBottom: () => void;
  onClearExecution: () => void;
  onClearValidation: () => void;
  onFileDownload: (fileName: string) => void;
  serverInfo: string | null;
  isFetchingServerInfo: boolean;
}

const fileRegex = /([a-zA-Z0-9_-]+\.(?:sql|yml|sh|ftl))/g;
const sqlKeywordsRegex = /\b(SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|SET|DELETE|CREATE|ALTER|DROP|TABLE|DATABASE|USE|GO|BEGIN|COMMIT|TRANSACTION|ROLLBACK|IF|EXISTS|AS|ON|AND|OR|NOT|NULL|PRIMARY|KEY|INT|NVARCHAR|VARCHAR|EXEC|DECLARE|WITH)\b/g;

export function TerminalView({
  executionLogs,
  validationLogs,
  consoleLogs,
  consoleQuery,
  setConsoleQuery,
  consoleTarget,
  setConsoleTarget,
  isConsoleExecuting,
  onExecuteConsole,
  onClearConsole,
  activeTab,
  onTabChange,
  isExecuting,
  terminalRef,
  autoScroll,
  onScroll,
  onScrollToBottom,
  onClearExecution,
  onClearValidation,
  onFileDownload,
  serverInfo,
  isFetchingServerInfo,
}: TerminalViewProps) {

  // ОПРЕДЕЛЯЕМ ПЕРЕМЕННУЮ currentLogs (теперь ошибки не будет)
  const currentLogs = activeTab === "execution" 
    ? executionLogs 
    : activeTab === "validation" 
      ? validationLogs 
      : consoleLogs;

  const handleCopy = () => {
    let text = "";
    if (activeTab === "console") {
      text = consoleLogs.map((log) => log.content).join("\n");
    } else {
      text = (currentLogs as string[]).join("\n");
    }
    navigator.clipboard.writeText(text);
    toast.info("Текст скопирован в буфер обмена");
  };

  const renderLine = (line: string, isError: boolean) => {
    const parts = line.split(fileRegex);
    return parts.map((part, index) => {
      if (part.match(fileRegex)) {
        return (
          <span
            key={index}
            onClick={() => onFileDownload(part)}
            className="text-amber-500 underline decoration-amber-500/30 underline-offset-4 cursor-pointer hover:text-amber-400 transition-colors font-bold"
          >
            {part}
          </span>
        );
      }
      if (!isError) {
        const sqlParts = part.split(sqlKeywordsRegex);
        return sqlParts.map((word, wordIndex) => {
          if (word.match(sqlKeywordsRegex)) {
            return <span key={wordIndex} className="text-amber-200 font-black">{word}</span>;
          }
          return word;
        });
      }
      return part;
    });
  };

  return (
    <Card className="bg-zinc-950 border-white/5 flex-grow flex flex-col h-full overflow-hidden shadow-2xl rounded-[2rem] border">
      <Tabs value={activeTab} onValueChange={(val) => onTabChange(val as any)} className="flex flex-col h-full">
        <CardHeader className="py-4 px-6 border-b border-white/5 bg-zinc-900/40 flex-row items-center justify-between space-y-0 shrink-0">
          <TabsList className="bg-black/50 border border-white/5 p-1 h-10 rounded-xl">
            <TabsTrigger value="execution" className="text-[10px] font-black uppercase tracking-widest px-5 data-[state=active]:bg-amber-500 data-[state=active]:text-black rounded-lg">
              <Terminal className="h-3.5 w-3.5 mr-2" /> Журнал
            </TabsTrigger>
            <TabsTrigger value="validation" className="text-[10px] font-black uppercase tracking-widest px-5 data-[state=active]:bg-emerald-600 data-[state=active]:text-white rounded-lg">
              <CheckSquare className="h-3.5 w-3.5 mr-2" /> Проверка
            </TabsTrigger>
            <TabsTrigger value="console" className="text-[10px] font-black uppercase tracking-widest px-5 data-[state=active]:bg-zinc-800 data-[state=active]:text-amber-400 rounded-lg">
              <Code2 className="h-3.5 w-3.5 mr-2" /> Консоль
            </TabsTrigger>
          </TabsList>

          <div className="flex items-center gap-4">
            <button onClick={handleCopy} className="text-zinc-500 hover:text-amber-500 transition-all"><Copy className="h-4 w-4" /></button>
            <button onClick={() => activeTab === 'execution' ? onClearExecution() : activeTab === 'validation' ? onClearValidation() : onClearConsole()} className="text-zinc-600 hover:text-rose-500 transition-all"><Eraser className="h-4 w-4" /></button>
          </div>
        </CardHeader>

        <CardContent className="p-0 flex-grow overflow-hidden relative">
          <div ref={terminalRef} onScroll={onScroll} className="absolute inset-0 p-8 overflow-y-auto font-mono text-[13px] leading-relaxed custom-scrollbar">
            
            <TabsContent value="execution" className="mt-0 h-full text-zinc-400">
              {executionLogs.length === 0 && !isExecuting ? (
                <div className="text-zinc-700 italic flex items-center gap-2">
                   <div className="w-1.5 h-1.5 rounded-full bg-zinc-800" /> Ожидание запуска сценария...
                </div>
              ) : (
                executionLogs.map((log, i) => (
                  <div key={i} className={`mb-1 ${log.includes("Error") ? "text-rose-400 border-l-2 border-rose-500 pl-3 bg-rose-500/5 py-1" : ""}`}>
                    {log.split("\n").map((line, j) => (
                      <div key={j} className={line.startsWith("$ ") ? "text-amber-500 font-bold mb-1 mt-3" : ""}>
                        {renderLine(line, log.includes("Error"))}
                      </div>
                    ))}
                  </div>
                ))
              )}
            </TabsContent>

            <TabsContent value="validation" className="mt-0 h-full text-emerald-400/80">
              {validationLogs.length === 0 ? (
                <div className="text-zinc-700 italic">Запустите валидацию для просмотра отчета...</div>
              ) : (
                validationLogs.map((log, i) => (
                  <div key={i} className={`mb-2 p-3 rounded-xl border border-emerald-500/10 ${log.includes("ОШИБКА") ? "bg-rose-500/10 text-rose-400 border-rose-500/20" : "bg-emerald-500/5"}`}>
                    {renderLine(log, log.includes("ОШИБКА"))}
                  </div>
                ))
              )}
            </TabsContent>

            <TabsContent value="console" className="mt-0 h-full flex flex-col gap-6">
              <div className="flex items-center justify-between p-4 bg-white/[0.02] border border-white/5 rounded-2xl">
                <div className="flex gap-2">
                  {(["sql-primary", "sql-secondary"] as const).map(t => (
                    <button key={t} onClick={() => setConsoleTarget(t)} className={`px-4 py-1.5 text-[10px] font-black uppercase tracking-widest rounded-full transition-all ${consoleTarget === t ? "bg-amber-500 text-black shadow-[0_0_15px_rgba(245,158,11,0.3)]" : "bg-zinc-800 text-zinc-500 hover:text-zinc-300"}`}>{t}</button>
                  ))}
                </div>
                <div className="flex items-center gap-4 text-[10px] font-bold text-zinc-500">
                  <span className={serverInfo ? "text-emerald-500" : "text-rose-500"}>{isFetchingServerInfo ? "Синхронизация..." : serverInfo || "Нет связи"}</span>
                  <button onClick={onExecuteConsole} disabled={isConsoleExecuting || !consoleQuery.trim()} className="bg-amber-500 hover:bg-amber-400 text-black px-6 py-2 rounded-full font-black uppercase flex items-center gap-2 disabled:opacity-20 transition-all active:scale-95">
                    {isConsoleExecuting ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />} Выполнить
                  </button>
                </div>
              </div>

              <textarea
                value={consoleQuery}
                onChange={(e) => setConsoleQuery(e.target.value)}
                placeholder="-- Введите SQL-запрос для выполнения..."
                className="bg-black/50 border border-white/5 rounded-2xl p-6 font-mono text-amber-200 h-48 focus:border-amber-500/30 focus:ring-1 focus:ring-amber-500/10 outline-none resize-none transition-all"
                spellCheck={false}
              />

              <div className="space-y-4">
                {consoleLogs.map((log, i) => (
                  log.type === "table" ? (
                    <div key={i} className="rounded-2xl border border-white/5 overflow-hidden bg-black/20">
                      <table className="w-full text-left text-xs font-mono">
                        <thead className="bg-white/[0.03] text-amber-500/70">
                          <tr>{log.columns?.map(c => <th key={c} className="p-4 border-b border-white/5 uppercase tracking-tighter">{c}</th>)}</tr>
                        </thead>
                        <tbody className="divide-y divide-white/5">
                          {log.rows?.map((r, ri) => (
                            <tr key={ri} className="hover:bg-white/[0.02]">
                              {r.map((cell, ci) => <td key={ci} className="p-4 text-zinc-300">{cell}</td>)}
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : (
                    <div key={i} className={`p-4 rounded-2xl font-mono text-xs ${log.type === 'error' ? 'bg-rose-500/10 text-rose-400 border border-rose-500/20' : 'bg-zinc-900/40 text-zinc-500'}`}>
                      {log.content}
                    </div>
                  )
                ))}
              </div>
            </TabsContent>
          </div>

          {!autoScroll && currentLogs.length > 0 && (
            <button onClick={onScrollToBottom} className="absolute bottom-8 right-8 bg-amber-500 text-black p-4 rounded-full shadow-2xl hover:scale-110 transition-all active:scale-95">
              <ArrowDownToLine className="h-5 w-5" />
            </button>
          )}
        </CardContent>
      </Tabs>
    </Card>
  );
}