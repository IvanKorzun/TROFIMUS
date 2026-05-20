import type { Task } from "@/types";
import { Checkbox } from "@/components/ui/checkbox";
import { Loader2, CheckCircle, XCircle, CornerDownRight, ListTree } from "lucide-react";
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";

interface TaskSelectorProps {
  tasks: Task[];
  isLoading: boolean;
  selectedTaskIds: Set<string>;
  validationStatus: Record<string, "idle" | "loading" | "success" | "error">;
  onTaskToggle: (taskId: string, checked: boolean) => void;
  onLabToggle: (labId: number, selectAll: boolean) => void;
}

export function TaskSelector({ tasks, isLoading, selectedTaskIds, validationStatus, onTaskToggle, onLabToggle }: TaskSelectorProps) {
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
          <Accordion type="multiple" className="w-full">
            {Object.entries(tasksByLab).map(([labId, labTasks]) => {
              const isAllSelected = labTasks.every((t) => selectedTaskIds.has(t.id));

              return (
                <AccordionItem 
                  key={labId} 
                  value={`lab-${labId}`} 
                  className="border-b border-white/5 px-6 hover:bg-white/[0.02] transition-all"
                >
                  <AccordionTrigger className="text-zinc-200 hover:text-amber-400 hover:no-underline py-5 group">
                    <span className="flex-1 text-left font-bold text-xs tracking-wide uppercase">
                      Лабораторная работа {labId}
                    </span>
                    <button
                      onClick={(e) => { e.stopPropagation(); onLabToggle(Number(labId), !isAllSelected); }}
                      className={`mr-4 text-[9px] font-black px-3 py-1 rounded-full border transition-all ${
                        isAllSelected 
                          ? "border-zinc-700 text-zinc-500" 
                          : "border-amber-500/50 text-amber-500 bg-amber-500/5 hover:bg-amber-500 hover:text-black"
                      }`}
                    >
                      {isAllSelected ? "СБРОСИТЬ" : "ВЫБРАТЬ ВСЕ"}
                    </button>
                  </AccordionTrigger>

                  <AccordionContent className="space-y-4 pb-6 pt-2">
                    {labTasks.map((task) => (
                      <div key={task.id} className="flex items-start space-x-4 group/item">
                        <Checkbox
                          id={task.id}
                          checked={selectedTaskIds.has(task.id)}
                          onCheckedChange={(checked) => onTaskToggle(task.id, checked as boolean)}
                          className="mt-0.5 border-zinc-700 data-[state=checked]:bg-amber-500 data-[state=checked]:border-amber-500 rounded-sm"
                        />
                        <div className="grid gap-1.5 flex-grow">
                          <div className="flex items-center justify-between">
                            <label 
                              htmlFor={task.id} 
                              className="text-xs font-medium text-zinc-400 cursor-pointer group-hover/item:text-zinc-100 transition-colors leading-snug"
                            >
                              {task.title}
                            </label>
                            
                            <div className="flex gap-2 shrink-0 ml-2">
                              {validationStatus[task.id] === "loading" && <Loader2 className="h-3 w-3 animate-spin text-amber-500" />}
                              {validationStatus[task.id] === "success" && <CheckCircle className="h-3.5 w-3.5 text-emerald-500 drop-shadow-[0_0_8px_rgba(16,185,129,0.3)]" />}
                              {validationStatus[task.id] === "error" && <XCircle className="h-3.5 w-3.5 text-rose-500" />}
                            </div>
                          </div>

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
                      </div>
                    ))}
                  </AccordionContent>
                </AccordionItem>
              );
            })}
          </Accordion>
        )}
      </CardContent>
    </Card>
  );
}