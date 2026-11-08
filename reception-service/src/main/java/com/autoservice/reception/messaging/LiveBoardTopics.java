package com.autoservice.reception.messaging;

public final class LiveBoardTopics {

    public static final String ENDPOINT = "/ws";
    public static final String TOPIC_PREFIX = "/topic";
    public static final String APP_PREFIX = "/app";

    public static final String BAYS = "/bays";
    public static final String CARS_IN_SERVICE = "/cars-in-service";

    public static final String BAYS_TOPIC = TOPIC_PREFIX + BAYS;
    public static final String CARS_IN_SERVICE_TOPIC = TOPIC_PREFIX + CARS_IN_SERVICE;

    private LiveBoardTopics() {
    }
}
