package org.jiangsu.xiaohashu.auth.config;


import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class ThreadPoolConfig {

    public Executor taskExecutor() {
        // 创建一个线程池
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 设置核心线程数
        executor.setCorePoolSize(10);
        // 设置最大线程数
        executor.setMaxPoolSize(50);
        //队伍容量
        executor.setQueueCapacity(200);
        // 设置线程活跃时间
        executor.setKeepAliveSeconds(30);
        // 设置线程名称前缀
        executor.setThreadNamePrefix("AuthExecutor-");


        //拒绝策略:由调用线程处理 (一般为主线程) 当线程池达到最大线程数并且队列已满时，任务会被拒绝
        executor.setWaitForTasksToCompleteOnShutdown(true);

        //设置等待时间，如果超过这个时间还没有销毁就强制销毁，以确保应用最后能够被关闭，而不是被没有完成的任务阻塞
        executor.setAwaitTerminationSeconds(60);

        executor.initialize();
        return executor;


    }




}
