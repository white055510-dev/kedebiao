package com.baishihao.kedebiao.utils

import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.GET

interface MyRetrofitService {
    @GET("count")
    fun addCount(): Call<ResponseBody>

    @GET("getupdate")
    fun getUpdateInfo(): Call<ResponseBody>
}