package com.back.global.exception;

import com.back.global.rsData.RsData;

// 비즈니스 로직에서 "의도적으로" 실패를 알릴 때 쓰는 예외
// resultCode(예: 401-1)까지 함께 담을 수 있어서 응답 형식을 하나로 통일할 수 있다.
public class ServiceException extends RuntimeException {
    private final String resultCode;
    private final String msg;

    public ServiceException(String resultCode, String msg) {
        super(resultCode + " : " + msg);
        this.resultCode = resultCode;
        this.msg = msg;
    }

    public RsData<Void> getRsData() {
        return new RsData<>(resultCode, msg);
    }
}
