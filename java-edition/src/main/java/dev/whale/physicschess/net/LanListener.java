package dev.whale.physicschess.net;

/** 局域网事件回调。回调在后台网络线程上触发，界面需要自己切回 UI 线程。 */
@FunctionalInterface
public interface LanListener {
    void onEvent(LanEvent event);
}
