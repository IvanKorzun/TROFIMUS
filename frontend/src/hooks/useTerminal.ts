import { useRef, useState, useCallback } from "react";

export function useTerminal() {
  const terminalRef = useRef<HTMLDivElement>(null);
  const [autoScroll, setAutoScroll] = useState(true);

  const scrollToBottom = useCallback(() => {
    if (terminalRef.current && autoScroll) {
      terminalRef.current.scrollTo({
        top: terminalRef.current.scrollHeight,
        behavior: "smooth", // Плавная прокрутка
      });
    }
  }, [autoScroll]);

  // Проверяем, прокрутил ли пользователь терминал вверх
  const handleScroll = () => {
    if (!terminalRef.current) return;
    const { scrollTop, scrollHeight, clientHeight } = terminalRef.current;

    // Если расстояние до низа меньше 10 пикселей - мы внизу, включаем автоскролл
    const isAtBottom = scrollHeight - scrollTop - clientHeight < 10;
    setAutoScroll(isAtBottom);
  };

  return {
    terminalRef,
    scrollToBottom,
    handleScroll,
    autoScroll,
    setAutoScroll,
  };
}
