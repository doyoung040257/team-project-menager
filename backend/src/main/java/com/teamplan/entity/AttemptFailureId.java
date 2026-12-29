package com.teamplan.entity;

import java.io.Serializable;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** attempt_failure의 PK (kind, subject_key) */
@Getter
@NoArgsConstructor
public class AttemptFailureId implements Serializable {

    private AttemptKind kind;
    private String subjectKey;

    public AttemptFailureId(AttemptKind kind, String subjectKey) {
        this.kind = kind;
        this.subjectKey = subjectKey;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AttemptFailureId)) {
            return false;
        }
        AttemptFailureId that = (AttemptFailureId) other;
        return kind == that.kind && Objects.equals(subjectKey, that.subjectKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, subjectKey);
    }
}
