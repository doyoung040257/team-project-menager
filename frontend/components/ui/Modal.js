"use client";

import { useEffect, useId, useRef } from "react";

/**
 * 모달 (design-guide 5.9). Esc로 닫고, 열리면 첫 입력칸(없으면 첫 버튼)으로 이동합니다.
 * small이면 확인 창(M-03) 크기와 역할로 그립니다
 */
export default function Modal({ title, onClose, small, children }) {
  const titleId = useId();
  const dialogRef = useRef(null);

  useEffect(() => {
    const first = dialogRef.current.querySelector("input, textarea, select, button");
    if (first) {
      first.focus();
    }
  }, []);

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape") {
        onClose();
      }
    }
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [onClose]);

  return (
    <div className="overlay">
      <div
        className={small ? "modal modal--sm" : "modal"}
        role={small ? "alertdialog" : "dialog"}
        aria-modal="true"
        aria-labelledby={titleId}
        ref={dialogRef}
      >
        <h2 className="modal__title" id={titleId}>
          {title}
        </h2>
        {children}
      </div>
    </div>
  );
}
