package com.autoservice.reception.service;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.VisitType;
import com.autoservice.reception.dto.request.CreateVisitRequest;
import com.autoservice.reception.dto.request.OrderedPartRequest;
import com.autoservice.reception.dto.request.OrderedWorkRequest;
import com.autoservice.reception.dto.response.ServiceWorkResponse;
import com.autoservice.reception.entity.ServiceWork;
import com.autoservice.reception.entity.ServiceWorkPart;
import com.autoservice.reception.entity.VisitWork;
import com.autoservice.reception.entity.VisitWorkPart;
import com.autoservice.reception.exception.BusinessRuleException;
import com.autoservice.reception.mapper.VisitMapper;
import com.autoservice.reception.repository.ServiceWorkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ServiceWorkService {

    public static final String SERVICE_WORKS = "service-works";

    private final ServiceWorkRepository serviceWorkRepository;
    private final VisitMapper visitMapper;

    @Cacheable(SERVICE_WORKS)
    @Transactional(readOnly = true)
    public List<ServiceWorkResponse> catalog() {
        return visitMapper.toCatalogResponses(serviceWorkRepository.findByActiveTrueOrderBySortOrderAsc());
    }

    @Transactional(readOnly = true)
    public List<VisitWork> resolve(CreateVisitRequest request) {
        List<OrderedWorkRequest> ordered = request.worksOrEmpty();
        boolean hasComplaint = request.complaint() != null && !request.complaint().isBlank();
        if (request.type() == VisitType.REPAIR) {
            if (!hasComplaint) {
                throw new BusinessRuleException("Complaint is required for a REPAIR visit");
            }
            if (!ordered.isEmpty()) {
                throw new BusinessRuleException("Works from the catalog can be ordered only for a SERVICE visit");
            }
            return List.of();
        }
        if (ordered.isEmpty()) {
            throw new BusinessRuleException("Choose at least one service work for a SERVICE visit");
        }

        Set<String> codes = new HashSet<>();
        ordered.forEach(work -> {
            if (!codes.add(work.code().trim())) {
                throw new BusinessRuleException("Service work " + work.code() + " is ordered more than once");
            }
        });
        Map<String, ServiceWork> catalog = serviceWorkRepository.findAllById(codes).stream()
                .filter(ServiceWork::isActive)
                .collect(Collectors.toMap(ServiceWork::getCode, Function.identity()));

        List<VisitWork> works = new ArrayList<>();
        for (OrderedWorkRequest order : ordered) {
            ServiceWork work = catalog.get(order.code().trim());
            if (work == null) {
                throw new BusinessRuleException("Unknown service work " + order.code());
            }
            works.add(toVisitWork(work, order));
        }
        return works;
    }

    private VisitWork toVisitWork(ServiceWork work, OrderedWorkRequest order) {
        Map<PartCategory, ServiceWorkPart> slots = new EnumMap<>(PartCategory.class);
        work.getParts().forEach(slot -> slots.put(slot.getCategory(), slot));

        Map<PartCategory, OrderedPartRequest> chosen = new EnumMap<>(PartCategory.class);
        for (OrderedPartRequest part : order.partsOrEmpty()) {
            if (!slots.containsKey(part.category())) {
                throw new BusinessRuleException(part.category() + " is not used by " + work.getTitle());
            }
            if (chosen.put(part.category(), part) != null) {
                throw new BusinessRuleException("Only one " + slots.get(part.category()).getLabel().toLowerCase()
                        + " can be chosen for " + work.getTitle());
            }
        }

        VisitWork visitWork = new VisitWork();
        visitWork.setCode(work.getCode());
        visitWork.setTitle(work.getTitle());
        visitWork.setCategory(work.getCategory());
        visitWork.setLaborHours(work.getLaborHours());
        for (ServiceWorkPart slot : work.getParts()) {
            OrderedPartRequest part = chosen.get(slot.getCategory());
            if (part == null && slot.isOptional()) {
                continue;
            }
            if (part == null) {
                throw new BusinessRuleException("Choose " + slot.getLabel().toLowerCase() + " for " + work.getTitle());
            }
            visitWork.getParts().add(new VisitWorkPart(slot.getCategory(), part.partNumber().trim(),
                    part.partName().trim(), part.quantity() != null ? part.quantity() : slot.getQuantity()));
        }
        return visitWork;
    }
}
