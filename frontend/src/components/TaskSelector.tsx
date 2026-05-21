import type { Task } from "@/types";
import { Checkbox } from "@/components/ui/checkbox";
import { Loader2, CheckCircle, XCircle, ListTree, CornerDownRight } from "lucide-react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";

interface TaskSelectorProps {
  tasks: Task[];
  isLoading: boolean;
  selectedTaskIds: Set<string>;
  validationStatus: Record<string, "idle" | "loading" | "success" | "error">;
  onTaskToggle: (taskId: string, checked: boolean) => void;
  onLabToggle: (labId: number, selectAll: boolean) => void;
  onDownloadLab?: (labId: number) => void;
}

export function TaskSelector({ tasks, isLoading, selectedTaskIds, validationStatus, onTaskToggle, onLabToggle, onDownloadLab }: TaskSelectorProps) {
  // Группировка задач по номеру лабы
  const tasksByLab = tasks.reduce((acc, task) => {
    if (!acc[task.labId]) acc[task.labId] = [];
    acc[task.labId].push(task);
    return acc;
  }, {} as Record<number, Task[]>);

  return (
    <Card className="bg-zinc-950/40 backdrop-blur-2xl border-0 h-full flex flex-col rounded-none shadow-2xl">
      <CardHeader className="shrink-0 pb-4 border-b border-white/5 bg-white/[0.01]">
        <div className="flex items-center gap-3 mb-1">
          <div className="p-2 bg-amber-500/10 rounded-lg">
            <ListTree className="w-5 h-5 text-amber-500" />
          </div>
          <div>
            <CardTitle className="text-zinc-100 text-sm font-black uppercase tracking-widest">
              Реестр задач
            </CardTitle>
            <CardDescription className="text-zinc-500 text-[10px] uppercase font-bold tracking-tighter mt-0.5">
              Выберите сценарии для выполнения
            </CardDescription>
          </div>
        </div>
      </CardHeader>

      <CardContent className="flex-grow overflow-y-auto custom-scrollbar p-0">
        {/* Кнопки Л1 Л2 Л3 - скачивание SSMS кода */}
        <div className="px-4 py-3 border-b border-white/5 flex flex-wrap gap-2">
          {Object.keys(tasksByLab).map((labId) => {
            const labTasks = tasksByLab[Number(labId)];
            const isAllSelected = labTasks.every((t) => selectedTaskIds.has(t.id));
            return (
              <div key={labId} className="flex gap-1">
                <button
                  onClick={() => onLabToggle(Number(labId), !isAllSelected)}
                  className={`px-3 py-1.5 rounded-l-md text-[10px] font-black uppercase tracking-wider transition-all ${
                    isAllSelected
                      ? "bg-amber-500 text-black"
                      : "bg-zinc-800 text-zinc-400 hover:bg-zinc-700 hover:text-zinc-200"
                  }`}
                >
                  Л{labId} {isAllSelected && "✓"}
                </button>
                <button
                  onClick={() => onDownloadLab && onDownloadLab(Number(labId))}
                  className="px-2 py-1.5 rounded-r-md text-[10px] font-black uppercase tracking-wider bg-emerald-500/20 text-emerald-500 hover:bg-emerald-500 hover:text-black transition-all"
                  title="Скачать SSMS скрипты"
                >
                  ↓
                </button>
              </div>
            );
          })}
        </div>
        
        {isLoading ? (
          <div className="p-6 space-y-6">
            {[1, 2, 3].map((i) => (
              <div key={i} className="animate-pulse space-y-3">
                <div className="h-4 w-32 bg-zinc-800 rounded-full" />
                <div className="h-3 w-full bg-zinc-900 rounded-lg" />
              </div>
            ))}
          </div>
        ) : (
          <div className="space-y-1">
            {Object.entries(tasksByLab).map(([labId, labTasks]) => (
              <div key={labId} className="border-b border-white/5 px-4 py-3">
                <div className="flex items-start gap-3">
                  <div className="shrink-0 mt-0.5">
                    <Checkbox
                      id={`lab-${labId}`}
                      checked={labTasks.every((t) => selectedTaskIds.has(t.id))}
                      onCheckedChange={(checked) => onLabToggle(Number(labId), checked as boolean)}
                      className="border-zinc-700 data-[state=checked]:bg-amber-500 data-[state=checked]:border-amber-500 rounded-sm"
                    />
                  </div>
                  <div className="flex-grow space-y-2">
                    <div className="flex items-center justify-between">
                      <span className="text-[10px] font-black text-amber-500 uppercase">Лабораторная работа {labId}</span>
                      <button
                        onClick={() => onLabToggle(Number(labId), !labTasks.every((t) => selectedTaskIds.has(t.id)))}
                        className="text-[9px] font-black px-2 py-0.5 rounded border border-amber-500/50 text-amber-500 bg-amber-500/5 hover:bg-amber-500 hover:text-black transition-all"
                      >
                        {labTasks.every((t) => selectedTaskIds.has(t.id)) ? "СБРОС" : "ВСЕ"}
                      </button>
                    </div>
                    {labTasks.map((task) => (
                      <div key={task.id} className="flex items-start gap-2 group/item ml-4">
                        <Checkbox
                          id={task.id}
                          checked={selectedTaskIds.has(task.id)}
                          onCheckedChange={(checked) => onTaskToggle(task.id, checked as boolean)}
                          className="mt-0.5 border-zinc-700 data-[state=checked]:bg-amber-500 data-[state=checked]:border-amber-500 rounded-sm"
                        />
                        <div className="flex-grow">
                          <label 
                            htmlFor={task.id} 
                            className="text-xs font-medium text-zinc-400 cursor-pointer group-hover/item:text-zinc-100 transition-colors leading-tight"
                          >
                            {task.title}
                          </label>
                          {task.dependencies.length > 0 && (
                            <div className="flex flex-wrap items-center gap-1.5 mt-1 opacity-50 group-hover/item:opacity-100 transition-opacity">
                              <CornerDownRight className="h-3 w-3 text-zinc-600" />
                              <span className="text-[9px] font-black text-zinc-600 uppercase tracking-tighter">Требуется:</span>
                              {task.dependencies.map((depId) => (
                                <span key={depId} className="px-1.5 py-0.5 rounded-sm bg-black/40 text-[9px] text-zinc-500 font-mono border border-white/5">
                                  {tasks.find(t => t.id === depId)?.title || depId}
                                </span>
                              ))}
                            </div>
                          )}
                        </div>
                        <div className="flex gap-2 ml-auto shrink-0">
                          {validationStatus[task.id] === "loading" && <Loader2 className="h-3 w-3 animate-spin text-amber-500" />}
                          {validationStatus[task.id] === "success" && <CheckCircle className="h-3.5 w-3.5 text-emerald-500 drop-shadow-[0_0_8px_rgba(16,185,129,0.3)]" />}
                          {validationStatus[task.id] === "error" && <XCircle className="h-3.5 w-3.5 text-rose-500" />}
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </CardContent>
    </Card>
  );
}