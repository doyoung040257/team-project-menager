"use client";

import Modal from "@/components/ui/Modal";

/** M-03 확인 창 (ui-spec 6.13): 제목, 결과 설명, "취소"와 실행 버튼 */
export default function ConfirmModal({ title, body, actionLabel, danger, busy, onConfirm, onCancel }) {
  return (
    <Modal title={title} onClose={onCancel} small>
      <p className="modal__body">{body}</p>
      <div className="modal__actions">
        <button className="btn btn--ghost" type="button" onClick={onCancel}>
          취소
        </button>
        <button className={danger ? "btn btn--danger" : "btn btn--primary"} type="button" onClick={onConfirm} disabled={busy}>
          {actionLabel}
        </button>
      </div>
    </Modal>
  );
}
