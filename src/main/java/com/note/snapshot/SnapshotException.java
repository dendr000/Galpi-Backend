// Copyright (c) dendr000. MIT License.
package com.note.snapshot;

// 되살리거나 되돌릴 수 없는 이유. 문구를 화면에 그대로 보여 준다.
public class SnapshotException extends RuntimeException {
    public SnapshotException(String message) {
        super(message);
    }
}
