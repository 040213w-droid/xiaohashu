package com.quanxiaoha.core;

import com.quanxiaoha.core.common.Result;

public interface IDGen {
    Result get(String key);
    boolean init();
}
