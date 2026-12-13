package com.quanxiaoha.core.common;

import com.quanxiaoha.core.IDGen;


public class ZeroIDGen implements IDGen {
    @Override
    public Result get(String key) {
        return new Result(0, Status.SUCCESS);
    }

    @Override
    public boolean init() {
        return true;
    }
}
