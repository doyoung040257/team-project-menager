"use client";

import { createContext, useContext, useEffect, useState } from "react";

/** 안내 메시지 (ui-spec 5.6, design-guide 5.9: 화면 아래 가운데, 3초) */
const ToastContext = createContext(() => {});

export function ToastProvider({ children }) {
  const [toast, setToast] = useState(null);

  useEffect(() => {
    if (!toast) {
      return;
    }
    const timer = setTimeout(() => setToast(null), 3000);
    return () => clearTimeout(timer);
  }, [toast]);

  function showToast(message) {
    // 같은 문구를 다시 띄워도 3초를 새로 세도록 매번 새 객체로 둡니다
    setToast({ message });
  }

  return (
    <ToastContext.Provider value={showToast}>
      {children}
      {toast && (
        <div className="toast" role="status" aria-live="polite">
          {toast.message}
        </div>
      )}
    </ToastContext.Provider>
  );
}

export function useToast() {
  return useContext(ToastContext);
}
