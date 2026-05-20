export interface Parameter {
  name: string;
  type: string;
  label: string;
  defaultValue?: string;
}

export interface Template {
  templateFile: string;
  outputName: string;
}

export interface Task {
  id: string;
  labId: number;
  title: string;
  dependencies: string[];
  requiredParameters: Parameter[];
  templates: Template[];
}

export interface ExecuteRequest {
  taskIds: string[];
  parameters: Record<string, string>;
  alreadyExecutedTaskIds?: string[];
  verbose?: boolean;
  screenshotBase64?: string;
  taskLogs?: Record<string, { executionLog: string; validationLog: string }>;
}

export interface ConsoleOutput {
  type: "text" | "table" | "error";
  content?: string;
  columns?: string[];
  rows?: string[][];
}
