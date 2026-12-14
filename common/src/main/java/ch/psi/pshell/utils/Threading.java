package ch.psi.pshell.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Utilities to simplify parallelization and synchronization.
 */
public class Threading {

    public static List<Future> fork(Callable[] callables) {
        return fork(callables, false);
    }

    public static List<Future> fork(Callable[] callables, boolean limitPoolSize) {
        return fork(callables, limitPoolSize, null);
    }

    public static List<Future> fork(Callable[] callables,String poolName) {
        return fork(callables, false, poolName);
    }

    public static List<Future> fork(Callable[] callables, boolean limitPoolSize, String poolName) {
        int threads = callables.length;
        if (limitPoolSize) {
            int processors = Runtime.getRuntime().availableProcessors();
            threads = (threads > processors) ? processors : threads;
        }
        List<Future> futures = new ArrayList<>();
        if (threads>0){
            ExecutorService executor = Executors.newFixedThreadPool(threads, new NamedThreadFactory(poolName, null, Thread.currentThread().getThreadGroup(), true));
            //ExecutorService executor = (poolName != null)
            //        ? Executors.newFixedThreadPool(threads, new NamedThreadFactory(poolName, null, Thread.currentThread().getThreadGroup(), true))
            //        : Executors.newFixedThreadPool(threads);


            for (Callable callable : callables) {
                futures.add(executor.submit(callable));
            }
            executor.shutdown();    //Will remove threads after execution
        }        
        return futures;

    }

    public static List join(List<Future> futures) throws InterruptedException, ExecutionException {
        List ret = new ArrayList();
        try {
            for (Future future : futures) {
                ret.add(future.get());
            }
        } catch (InterruptedException ex) {
            for (Future future : futures) {
                if (!future.isDone()) {
                    future.cancel(true);
                }
            }
            throw ex;
        }
        return ret;
    }

    public static List parallelize(Callable[] callables) throws InterruptedException, ExecutionException {
        return parallelize(callables, false);
    }

    public static List<Future> parallelize(Callable[] callables, boolean limitPoolSize) throws InterruptedException, ExecutionException {
        return parallelize(callables, limitPoolSize, null);
    }
    
    public static List<Future> parallelize(Callable[] callables,String poolName) throws InterruptedException, ExecutionException {
        return parallelize(callables, false, poolName);
    }    

    public static List<Future> parallelize(Callable[] callables, boolean limitPoolSize, String poolName) throws InterruptedException, ExecutionException {
        List<Future> futures = fork(callables, limitPoolSize, poolName);
        return join(futures);
    }

    public static boolean stop(Thread thread, boolean force, int waitMillis) throws InterruptedException {
        if ((thread!=null) && (thread.isAlive())) {
            thread.interrupt();
            Thread.sleep(0);
            Chrono chrono = new Chrono();
            if (waitMillis > 0) {
                try {
                    chrono.waitCondition(new Condition() {
                        @Override
                        public boolean evaluate() throws InterruptedException {
                            if (!thread.isAlive()) {
                                return true;
                            } else if (!thread.isInterrupted()) {
                                thread.interrupt();                                
                            }
                            return false;                            
                        }
                    }, waitMillis);
                    return true;
                } catch (TimeoutException ex) {                    
                    if (force) {
                        Thread.sleep(0);
                        if (thread.isAlive()) {
                            Logger.getLogger(Threading.class.getName()).severe("Cannot stop thread: " + thread.getName());
                        }
                        return !thread.isAlive();
                    }                    
                }
            }
            return false;
        }
        return true;
    }

    public static ScheduledExecutorService scheduleAtFixedRateNotRetriggerable(final Runnable task,
            final long delay, final long interval, final TimeUnit timeUnit, final String threadName) {
        ScheduledExecutorService scheduler = threadName == null
                ? Executors.newSingleThreadScheduledExecutor()
                : Executors.newSingleThreadScheduledExecutor(new NamedThreadFactory(threadName));
        Runnable timer = new Runnable() {
            @Override
            public void run() {
                final long interval_ms = ((timeUnit!=TimeUnit.MILLISECONDS) && (interval >= 0)) ?
                        timeUnit.convert(interval, TimeUnit.MILLISECONDS) : interval;
                if (!scheduler.isShutdown()) {
                    Chrono chrono = new Chrono();
                    try {
                        task.run();
                    } catch (Exception ex) {
                        Logger.getLogger(Threading.class.getName()).fine("Exception in scheduler thead " + Thread.currentThread().getName() + ": " + ex.getMessage());
                    }
                    if (interval_ms >= 0) {
                        if (!scheduler.isShutdown() && !Thread.currentThread().isInterrupted()) {
                            scheduler.schedule(this, Math.max(0, interval_ms - chrono.getEllapsed()), TimeUnit.MILLISECONDS);
                        }
                    }
                }
            }
        };
        scheduler.schedule(timer, delay, timeUnit);
        return scheduler;
    }

    public interface SupplierWithException<T> {

        T get() throws Exception;
    }

    public static class VisibleCompletableFuture<T> extends CompletableFuture<T> {

        private volatile Thread runningThread;
        final Object lock = new Object();

        void setRunningThread() {
            runningThread = Thread.currentThread();
            
            synchronized (lock) {                
                lock.notifyAll();
            }
        }

        public Thread getRunningThread() {
            return runningThread;
        }

        public Thread waitRunningThread(int timeout) throws InterruptedException {
            if (runningThread == null) {
                synchronized (lock) {                
                    try {
                        lock.wait(timeout);
                    } catch (Exception ex) {
                    }
                }
            }
            return runningThread;
        }            
        
        public void interrupt(){
            try {
                Thread runningThread = waitRunningThread(3000);
                if ((runningThread != null)  &&  !isDone()){
                    runningThread.interrupt();
                }
            } catch (Exception ex) {
            }            
        }
    }

    //CompletableFuture generation settting completeExceptionally 
    public static VisibleCompletableFuture<?> getFuture(final SupplierWithException<?> supplier) {
        return getFuture(supplier, ForkJoinPool.commonPool());
    }

    public static VisibleCompletableFuture<?> getPrivateThreadFuture(final SupplierWithException<?> supplier) {        
        return getPrivateThreadFuture(supplier, null);
    }
    
    public static VisibleCompletableFuture<?> getPrivateThreadFuture(final SupplierWithException<?> supplier, String name) {        
        ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r);
            if (name!=null){
                t.setName(name);
            }
            t.setDaemon(true);    
            return t;
        });
        VisibleCompletableFuture future =  getFuture(supplier, executor);
        future.whenComplete((res, ex) -> executor.shutdown());
        return future;      
    }

    public static VisibleCompletableFuture<?> getVolatileThreadFuture(final SupplierWithException<?> supplier) {        
        return getVolatileThreadFuture(supplier, null);
    }

    public static VisibleCompletableFuture<?> getVolatileThreadFuture(SupplierWithException<?> supplier, String name) {
        Executor executor = command -> {
            Thread t = new Thread(command);
            if (name!=null){
                t.setName(name);
            }
            t.setDaemon(true);
            t.start();
        };
        return getFuture(supplier, executor);
    }    

    public static VisibleCompletableFuture<?> getFuture(final SupplierWithException<?> supplier, Executor executor) {
        VisibleCompletableFuture<Object> ret = new VisibleCompletableFuture<>();
        CompletableFuture.supplyAsync(() -> {
            try {
                ret.setRunningThread();
                Object obj = supplier.get();
                ret.complete(obj);
                return obj;
            } catch (Throwable ex) {
                Logger.getLogger(Threading.class.getName()).log(Level.FINER, null, ex);
                ret.completeExceptionally(ex);
                if (ex instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
            return null;
        }, executor);

        return ret;
    }

    public interface RunnableWithException {

        void run() throws Exception;
    }

    public static VisibleCompletableFuture<?> getFuture(final RunnableWithException runnable) {
        return getFuture(runnable, ForkJoinPool.commonPool());
    }

    public static VisibleCompletableFuture<?> getPrivateThreadFuture(final RunnableWithException runnable) {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        VisibleCompletableFuture ret =  getFuture(runnable, executor);
        executor.shutdown();
        return ret;
    }
    
    public static VisibleCompletableFuture<?> getFuture(RunnableWithException runnable, Executor executor) {
        VisibleCompletableFuture<Object> ret = new VisibleCompletableFuture<>();
        CompletableFuture.runAsync(() -> {
            try {
                ret.setRunningThread();
                runnable.run();
                ret.complete(null);
            } catch (Throwable ex) {
                Logger.getLogger(Threading.class.getName()).log(Level.FINER, null, ex);
                ret.completeExceptionally(ex);
                if (ex instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
        }, executor);
        return ret;
    }
    
    public static void printStackTrace(Thread thread, int limit){
        if (thread==null){
            thread = Thread.currentThread();
        }
        System.out.println("Stack trace for thread " + thread.getName()+ ":");
        StackTraceElement[] elements =thread .getStackTrace();
        for (int i = 2; i < elements.length; i++) {                     
             StackTraceElement s = elements[i];
             System.out.println("\tat " + s.getClassName() + "." + s.getMethodName() + "(" + s.getFileName() + ":" + s.getLineNumber() + ")");
             if ((limit>=0) && (i>=limit)){
                 break;
             }
        }        
    }
   
    public static Thread newDaemonThread(Runnable task){
        return newDaemonThread(task,null);
    }
    
    public static Thread newDaemonThread(Runnable task, String name){
        Thread thread = (name==null) ? new Thread(task) : new Thread(task, name);
        thread.setDaemon(true);
        return thread;
    }
}
