package com.leadfix.common.mapper;

public interface Mapper<S, T> {

    T map(S source);
}
