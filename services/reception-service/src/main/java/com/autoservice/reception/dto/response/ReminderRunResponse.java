package com.autoservice.reception.dto.response;

public record ReminderRunResponse(
        int carsChecked,
        int emailsQueued,
        int itemsReminded
) {
}
