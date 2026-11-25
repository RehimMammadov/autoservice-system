package com.autoservice.parts.service;

import com.autoservice.common.command.ClosePartRequestsCommand;
import com.autoservice.common.event.parts.PartRequestChangedEvent;
import com.autoservice.parts.entity.PartRequest;
import com.autoservice.parts.entity.SupplierOrder;
import com.autoservice.parts.exception.BusinessRuleException;
import com.autoservice.parts.exception.ConflictException;
import com.autoservice.parts.model.PartRequestStatus;
import com.autoservice.parts.model.SupplierOrderStatus;
import com.autoservice.parts.repository.PartRequestRepository;
import com.autoservice.parts.repository.SparePartRepository;
import com.autoservice.parts.repository.SupplierOrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PartRequestServiceTest {

    @Mock
    private PartRequestRepository requestRepository;

    @Mock
    private SparePartRepository sparePartRepository;

    @Mock
    private SupplierOrderRepository supplierOrderRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PartRequestService service;

    @Test
    void closesOpenRequestsWhosePartIsInNoFault() {
        PartRequest inFault = request(1L, "SPK-001", PartRequestStatus.RECEIVED);
        PartRequest ordered = request(2L, "CHAIN-01", PartRequestStatus.ORDERED);
        ordered.setSupplierOrder(order(6L, SupplierOrderStatus.ORDERED));
        PartRequest notInCatalog = request(3L, null, PartRequestStatus.NEW);
        when(requestRepository.findByVisitIdAndStatusIn(eq(9L), anyCollection()))
                .thenReturn(List.of(inFault, ordered, notInCatalog));

        int closed = service.closeNotInFaults(ClosePartRequestsCommand.of("c-1", 9L, 4L, List.of("SPK-001")));

        assertThat(closed).isEqualTo(2);
        assertThat(inFault.getStatus()).isEqualTo(PartRequestStatus.RECEIVED);
        assertThat(List.of(ordered, notInCatalog)).allSatisfy(request -> {
            assertThat(request.getStatus()).isEqualTo(PartRequestStatus.REJECTED);
            assertThat(request.getRejectReason()).isEqualTo(PartRequestService.CLOSED_BY_INSPECTION);
            assertThat(request.getHandledBy()).isEqualTo(PartRequestService.SYSTEM_USER);
        });
        List<PartRequestChangedEvent> events = events(2);
        assertThat(events).allSatisfy(event -> assertThat(event.closedByInspection()).isTrue());
        assertThat(events).extracting(PartRequestChangedEvent::openSupplierOrderId).containsExactly(6L, null);
    }

    @Test
    void doesNotAskToCancelAnOrderThatIsAlreadyDelivered() {
        PartRequest received = request(5L, "MNT-01", PartRequestStatus.RECEIVED);
        received.setSupplierOrder(order(3L, SupplierOrderStatus.DELIVERED));
        when(requestRepository.findByVisitIdAndStatusIn(eq(13L), anyCollection())).thenReturn(List.of(received));

        service.closeNotInFaults(ClosePartRequestsCommand.of("c-2", 13L, 5L, List.of()));

        assertThat(events(1).get(0).openSupplierOrderId()).isNull();
    }

    @Test
    void letsTheMechanicRemoveHisNewRequest() {
        PartRequest request = request(1L, null, PartRequestStatus.NEW);
        when(requestRepository.findForUpdateById(1L)).thenReturn(Optional.of(request));

        service.remove(1L, "mechanic", Set.of("MECHANIC"));

        verify(requestRepository).delete(request);
        PartRequestChangedEvent event = events(1).get(0);
        assertThat(event.status()).isEqualTo(PartRequestService.REMOVED);
        assertThat(event.reason()).isEqualTo("Removed by mechanic");
    }

    @Test
    void letsTheWarehouseRemoveARequestOfAnyMechanic() {
        PartRequest request = request(1L, null, PartRequestStatus.NEW);
        when(requestRepository.findForUpdateById(1L)).thenReturn(Optional.of(request));

        service.remove(1L, "warehouse", Set.of("WAREHOUSE"));

        verify(requestRepository).delete(request);
    }

    @Test
    void keepsARequestOfAnotherMechanic() {
        PartRequest request = request(1L, null, PartRequestStatus.NEW);
        request.setRequestedBy("admin");
        when(requestRepository.findForUpdateById(1L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.remove(1L, "mechanic", Set.of("MECHANIC")))
                .isInstanceOf(BusinessRuleException.class);
        verify(requestRepository, never()).delete(any());
    }

    @Test
    void keepsAnOrderedRequest() {
        when(requestRepository.findForUpdateById(2L))
                .thenReturn(Optional.of(request(2L, "CHAIN-01", PartRequestStatus.ORDERED)));

        assertThatThrownBy(() -> service.remove(2L, "mechanic", Set.of("MECHANIC")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("only a new request");
        verify(eventPublisher, never()).publishEvent(any());
    }

    private PartRequest request(Long id, String partNumber, PartRequestStatus status) {
        PartRequest request = new PartRequest();
        request.setId(id);
        request.setVisitId(9L);
        request.setPartNumber(partNumber);
        request.setPartName("Part " + id);
        request.setQuantity(1);
        request.setRequestedBy("mechanic");
        request.setStatus(status);
        return request;
    }

    private SupplierOrder order(Long id, SupplierOrderStatus status) {
        SupplierOrder order = new SupplierOrder();
        order.setId(id);
        order.setStatus(status);
        return order;
    }

    private List<PartRequestChangedEvent> events(int count) {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(count)).publishEvent(captor.capture());
        return captor.getAllValues().stream().map(PartRequestChangedEvent.class::cast).toList();
    }
}
