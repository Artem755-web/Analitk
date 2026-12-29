
package com.example.Analitik.ETL.extrcat.Transform;

public interface DataTransformer<R, T> {

    T transform(R raw);
}
