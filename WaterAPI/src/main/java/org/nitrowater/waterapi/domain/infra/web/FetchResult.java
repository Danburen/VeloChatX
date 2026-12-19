package org.nitrowater.waterapi.domain.infra.web;


import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class FetchResult<T> {
    private final T data;
    private final boolean success;
    private final HttpStatus httpStatus;
    private final String message;

    public FetchResult(T data, boolean success, HttpStatus httpStatus, String message) {
        this.data = data;
        this.success = success;
        this.httpStatus = httpStatus;
        this.message = message;
    }

    public FetchResult(T data, boolean success, HttpStatus httpStatus) {
        this.data = data;
        this.success = success;
        this.httpStatus = httpStatus;
        this.message = httpStatus.getReasonPhrase();
    }

    public static <T> FetchResult<T> success(T data){
        return new FetchResult<T>(data, true, HttpStatus.OK, "Operation successful");
    }


    public static <T> FetchResult<T> error(HttpStatus httpStatus){
        return new FetchResult<T>(null, false, httpStatus, "waring");
    }

    public static <T> FetchResult<T> error(HttpStatus httpStatus, String message){
        return new FetchResult<T>(null, false, httpStatus, message);
    }
}
