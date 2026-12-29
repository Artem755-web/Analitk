package com.example.Analitik.ETL.extrcat.load;


import java.util.List;

public interface DataLoader<T, R> {

    R load(T record, Long companyId);

    R loadAll(List<T> records, Long companyId);
}
