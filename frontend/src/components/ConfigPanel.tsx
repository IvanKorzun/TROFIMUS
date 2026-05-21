import type { Parameter } from "@/types";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Loader2,
  Zap,
  ShieldCheck,
  FileDown,
  Power,
  Settings,
  User,
  History,
  RefreshCw
} from "lucide-react";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";


interface ConfigPanelProps {
  requiredParams: Parameter[];
  parameters: Record<string, string>;
  onParameterChange: (name: string, value: string) => void;
  downloadFormat: "zip" | "pdf";
  setDownloadFormat: (format: "zip" | "pdf") => void;
  studentGroup: string;
  setStudentGroup: (val: string) => void;
  studentName: string;
  setStudentName: (val: string) => void;
  teacherName: string;
  setTeacherName: (val: string) => void;
  verbose: boolean;
  setVerbose: (val: boolean) => void;

  isExecuting: boolean;
  isValidating: boolean;
  isContainersRunning: boolean;
  hasSelectedTasks: boolean;
  isAnyTaskExecuted: boolean;
  validationStatus: Record<string, "idle" | "loading" | "success" | "error">;
  selectedTaskIds: Set<string>;
  progress: number;

  onExecute: () => void;
  onValidate: () => void;
  onTeardown: () => void;
  onDownload: () => void;
  onDownloadLab?: (labId: number) => void;
  selectedLabs?: number[];
  onReset: () => void;
}

export function ConfigPanel(props: ConfigPanelProps) {

  return (
    <Card className="bg-zinc-900/40 backdrop-blur-3xl border-white/5 flex flex-col shrink-0 rounded-[2rem] shadow-2xl border">
      <CardHeader className="shrink-0 border-b border-white/5 bg-white/[0.02] px-8 py-6">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-amber-500/10 rounded-xl">
            <Settings className="w-5 h-5 text-amber-500" />
          </div>
          <div>
            <CardTitle className="text-zinc-100 text-lg font-black uppercase tracking-widest">
              Конфигурация
            </CardTitle>
            <CardDescription className="text-zinc-500 text-xs font-bold uppercase tracking-tighter mt-0.5">
              Настройка переменных окружения и метаданных
            </CardDescription>
          </div>
        </div>
      </CardHeader>

      <CardContent className="space-y-8 p-8">
        {props.requiredParams.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-8 border-2 border-dashed border-white/5 rounded-3xl bg-black/20">
            <Settings className="w-8 h-8 text-zinc-800 mb-2" />
            <p className="text-[10px] text-zinc-600 font-black uppercase tracking-widest text-center">
              Параметры не требуются.<br/>Выберите задачи в реестре справа.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
            {props.requiredParams.map((param) => {
              if (param.name === "restorePointSeconds") {
                return (
                  <div key={param.name} className="col-span-1 md:col-span-2 p-6 bg-black/40 border border-amber-500/10 rounded-[1.5rem] space-y-6">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-3">
                        <History className="w-4 h-4 text-amber-500" />
                        <h4 className="text-[11px] font-black text-zinc-100 uppercase tracking-widest">Точка восстановления</h4>
                      </div>
                      <div className="px-3 py-1 bg-amber-500/10 border border-amber-500/20 rounded-lg">
                        <span className="text-[10px] font-mono font-black text-amber-500">СМЕЩЕНИЕ: -{props.parameters[param.name] || "3"}с</span>
                      </div>
                    </div>
                    <div className="relative px-2">
                      <input type="range" min="0" max="10" step="1" value={props.parameters[param.name] || "3"} onChange={(e) => props.onParameterChange(param.name, e.target.value)} className="w-full h-1.5 bg-zinc-800 rounded-full appearance-none cursor-pointer accent-amber-500" style={{ direction: "rtl" }} />
                    </div>
                  </div>
                );
              }
              return (
                <div key={param.name} className="space-y-2">
                  <label className="text-[10px] font-black text-zinc-500 uppercase tracking-widest ml-1">{param.label}</label>
                  <Input type={param.type === "password" ? "password" : "text"} value={props.parameters[param.name] || ""} onChange={(e) => props.onParameterChange(param.name, e.target.value)} placeholder={param.defaultValue} className="bg-black/20 border-white/5 text-zinc-200 h-11 rounded-xl focus:border-amber-500/30 transition-all placeholder:text-zinc-800" />
                </div>
              );
            })}
          </div>
        )}

        {props.downloadFormat === "pdf" && (
          <div className="space-y-4 pt-8 border-t border-white/5">
            <div className="flex items-center gap-2 mb-2">
              <User className="w-4 h-4 text-emerald-500" />
              <h3 className="text-[10px] font-black text-zinc-100 uppercase tracking-widest">Данные отчета</h3>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              {[
                { label: "Группа", val: props.studentGroup, set: props.setStudentGroup },
                { label: "Студент", val: props.studentName, set: props.setStudentName },
                { label: "Преподаватель", val: props.teacherName, set: props.setTeacherName },
              ].map((f) => (
                <div key={f.label} className="space-y-1.5">
                  <label className="text-[9px] font-bold text-zinc-600 uppercase ml-1">{f.label}</label>
                  <Input value={f.val} onChange={(e) => f.set(e.target.value)} className="bg-black/20 border-white/5 h-10 text-xs rounded-xl" />
                </div>
              ))}
            </div>
          </div>
        )}
      </CardContent>

      <div className="p-6 bg-black/40 border-t border-white/5 space-y-6">
        {/* Прогресс выполнения */}
        {(props.isExecuting || props.progress === 100) && (
          <div className="space-y-2">
            <div className="flex justify-between text-[9px] font-black text-amber-500 uppercase tracking-widest">
              <span>Статус выполнения</span>
              <span>{props.progress}%</span>
            </div>
            <div className="w-full h-1 bg-zinc-800 rounded-full overflow-hidden">
              <div className={`h-full transition-all duration-1000 ease-out ${props.progress === 100 ? "bg-emerald-500" : "bg-amber-500"}`} style={{ width: `${props.progress}%` }} />
            </div>
          </div>
        )}

        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-4 flex-wrap">
             <div className="flex items-center gap-2">
                <Checkbox id="v" checked={props.verbose} onCheckedChange={(c) => props.setVerbose(c as boolean)} className="border-zinc-700 data-[state=checked]:bg-amber-500 rounded-md" />
                <label htmlFor="v" className="text-[10px] font-black text-zinc-500 uppercase cursor-pointer whitespace-nowrap">Логи</label>
             </div>
             <div className="h-4 w-px bg-white/10 hidden sm:block" />
             <div className="flex items-center gap-1 bg-black/40 p-1 rounded-xl border border-white/5">
                {(['pdf', 'zip'] as const).map(f => (
                  <button key={f} onClick={() => props.setDownloadFormat(f)} className={`px-4 py-1 text-[9px] font-black uppercase rounded-lg transition-all ${props.downloadFormat === f ? "bg-zinc-800 text-amber-500" : "text-zinc-600"}`}>{f}</button>
                ))}
             </div>
          </div>

          <div className="flex items-center gap-2 ml-auto">
            <Button 
              variant="outline" 
              onClick={props.onDownload} 
              disabled={props.selectedTaskIds.size === 0 || props.isExecuting} 
              className="border-white/5 text-zinc-400 hover:bg-white/5 rounded-xl h-10 px-4 text-[9px] font-black uppercase transition-all"
            >
              <FileDown className="w-3.5 h-3.5 mr-1.5" /> Экспорт
            </Button>

            <Button 
              variant="outline" 
              onClick={props.onValidate} 
              disabled={!props.isContainersRunning || props.isValidating} 
              className="border-emerald-500/20 text-emerald-500 hover:bg-emerald-500/10 rounded-xl h-10 px-4 text-[9px] font-black uppercase transition-all"
            >
              {props.isValidating ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <ShieldCheck className="w-3.5 h-3.5 mr-1.5" />} Проверить
            </Button>

            <Button 
              onClick={props.onExecute} 
              disabled={!props.hasSelectedTasks || props.isExecuting} 
              className="bg-amber-500 hover:bg-amber-400 text-black rounded-xl h-10 px-6 text-[9px] font-black uppercase tracking-widest transition-all active:scale-95"
            >
              {props.isExecuting ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Zap className="w-3.5 h-3.5 mr-1.5" />} Запустить
            </Button>

            {props.onReset && (
              <Button 
                variant="ghost"
                onClick={props.onReset}
                className="text-zinc-500 hover:text-rose-400 hover:bg-rose-500/10 rounded-xl h-10 px-3 text-[9px] font-black uppercase transition-all"
                title="Сбросить всё"
              >
                <RefreshCw className="w-3.5 h-3.5" />
              </Button>
            )}

            <Button 
              variant="destructive" 
              onClick={props.onTeardown} 
              disabled={!props.isContainersRunning || props.isExecuting} 
              className="bg-rose-600/10 text-rose-500 border border-rose-500/20 hover:bg-rose-600 hover:text-white rounded-xl h-10 px-3 shrink-0 transition-all active:scale-95"
            >
              <Power className="w-4 h-4" />
            </Button>
          </div>
        </div>
      </div>
    </Card>
  );
}