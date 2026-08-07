package com.oswram.tiksaver_mobil;

public interface RepositoryCallback<T> {
    void onSuccess(T data);

    void onError(String message);
}
