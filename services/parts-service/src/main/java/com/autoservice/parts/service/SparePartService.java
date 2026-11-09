package com.autoservice.parts.service;

import com.autoservice.parts.dto.request.SparePartRequest;
import com.autoservice.parts.dto.request.StockChangeRequest;
import com.autoservice.parts.dto.response.SparePartResponse;
import com.autoservice.parts.entity.SparePart;
import com.autoservice.parts.exception.BusinessRuleException;
import com.autoservice.parts.exception.ConflictException;
import com.autoservice.parts.exception.NotFoundException;
import com.autoservice.parts.mapper.SparePartMapper;
import com.autoservice.parts.repository.SparePartRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class SparePartService {

    private final SparePartRepository sparePartRepository;
    private final SparePartMapper sparePartMapper;
    private final ReservationService reservationService;
    private final StockMonitor stockMonitor;

    @Transactional(readOnly = true)
    public List<SparePartResponse> findAll() {
        return sparePartMapper.toResponses(sparePartRepository.findAllByOrderByPartNumberAsc());
    }

    @Transactional(readOnly = true)
    public List<SparePartResponse> findLowStock() {
        return sparePartMapper.toResponses(sparePartRepository.findLowStock());
    }

    @Transactional(readOnly = true)
    public SparePartResponse findById(Long id) {
        return sparePartMapper.toResponse(get(id));
    }

    @Transactional(readOnly = true)
    public SparePartResponse findByPartNumber(String partNumber) {
        return sparePartRepository.findByPartNumber(normalize(partNumber))
                .map(sparePartMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Part " + normalize(partNumber) + " not found"));
    }

    @Transactional
    public SparePartResponse create(SparePartRequest request) {
        String partNumber = normalize(request.partNumber());
        if (sparePartRepository.existsByPartNumber(partNumber)) {
            throw new ConflictException("Part " + partNumber + " already exists");
        }
        SparePart part = new SparePart();
        sparePartMapper.update(request, part);
        part.setPartNumber(partNumber);
        part.setName(request.name().trim());
        part = sparePartRepository.save(part);
        log.info("Part {} \"{}\" added: price {}, stock {}, min {}", part.getPartNumber(), part.getName(),
                part.getPrice(), part.getStockQuantity(), part.getMinStockLevel());
        stockMonitor.check(part);
        return sparePartMapper.toResponse(part);
    }

    @Transactional
    public SparePartResponse update(Long id, SparePartRequest request) {
        SparePart part = getForUpdate(id);
        String partNumber = normalize(request.partNumber());
        if (!part.getPartNumber().equals(partNumber) && sparePartRepository.existsByPartNumber(partNumber)) {
            throw new ConflictException("Part " + partNumber + " already exists");
        }
        if (!part.getPartNumber().equals(partNumber) && part.getReservedQuantity() > 0) {
            throw new ConflictException("Part number of " + part.getPartNumber()
                    + " cannot change while it is reserved");
        }
        requireStockCoversReservations(part, request.stockQuantity());
        int previousStock = part.getStockQuantity();
        sparePartMapper.update(request, part);
        part.setPartNumber(partNumber);
        part.setName(request.name().trim());
        log.info("Part {} updated: price {}, stock {}, min {}", part.getPartNumber(), part.getPrice(),
                part.getStockQuantity(), part.getMinStockLevel());
        afterStockChange(part, part.getStockQuantity() - previousStock);
        return sparePartMapper.toResponse(part);
    }

    @Transactional
    public SparePartResponse changeStock(Long id, StockChangeRequest request) {
        SparePart part = getForUpdate(id);
        int newStock = part.getStockQuantity() + request.delta();
        if (newStock < 0) {
            throw new BusinessRuleException("Stock of " + part.getPartNumber() + " cannot become negative");
        }
        requireStockCoversReservations(part, newStock);
        part.setStockQuantity(newStock);
        log.info("Stock of {} changed by {}: now {} ({} reserved)", part.getPartNumber(), request.delta(),
                newStock, part.getReservedQuantity());
        afterStockChange(part, request.delta());
        return sparePartMapper.toResponse(part);
    }

    @Transactional
    public void delete(Long id) {
        SparePart part = getForUpdate(id);
        if (part.getReservedQuantity() > 0) {
            throw new ConflictException("Part " + part.getPartNumber() + " is reserved and cannot be deleted");
        }
        part.getAnalogs().forEach(analog -> analog.getAnalogs().remove(part));
        part.getAnalogs().clear();
        sparePartRepository.delete(part);
        log.info("Part {} deleted", part.getPartNumber());
    }

    @Transactional(readOnly = true)
    public List<SparePartResponse> findAnalogs(Long id) {
        SparePart part = sparePartRepository.findWithAnalogsById(id)
                .orElseThrow(() -> new NotFoundException("Part " + id + " not found"));
        return sparePartMapper.toResponses(part.getAnalogs().stream()
                .sorted(Comparator.comparingInt(SparePart::getAvailableQuantity).reversed()
                        .thenComparing(SparePart::getPartNumber))
                .toList());
    }

    @Transactional
    public List<SparePartResponse> addAnalog(Long id, Long analogId) {
        if (id.equals(analogId)) {
            throw new BusinessRuleException("A part cannot be an analog of itself");
        }
        SparePart part = get(id);
        SparePart analog = get(analogId);
        part.getAnalogs().add(analog);
        analog.getAnalogs().add(part);
        log.info("Parts {} and {} marked as analogs", part.getPartNumber(), analog.getPartNumber());
        return sparePartMapper.toResponses(part.getAnalogs());
    }

    @Transactional
    public void removeAnalog(Long id, Long analogId) {
        SparePart part = get(id);
        SparePart analog = get(analogId);
        if (!part.getAnalogs().remove(analog)) {
            throw new NotFoundException("Part " + analog.getPartNumber() + " is not an analog of "
                    + part.getPartNumber());
        }
        analog.getAnalogs().remove(part);
        log.info("Parts {} and {} are no longer analogs", part.getPartNumber(), analog.getPartNumber());
    }

    private void afterStockChange(SparePart part, int delta) {
        if (delta > 0) {
            reservationService.fulfillWaiting(part);
        }
        sparePartRepository.flush();
        stockMonitor.check(part);
    }

    private void requireStockCoversReservations(SparePart part, int stock) {
        if (stock < part.getReservedQuantity()) {
            throw new BusinessRuleException("Stock of " + part.getPartNumber() + " cannot be lower than reserved "
                    + part.getReservedQuantity());
        }
    }

    private SparePart get(Long id) {
        return sparePartRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Part " + id + " not found"));
    }

    private SparePart getForUpdate(Long id) {
        return sparePartRepository.findForUpdateById(id)
                .orElseThrow(() -> new NotFoundException("Part " + id + " not found"));
    }

    private String normalize(String partNumber) {
        return partNumber.trim().toUpperCase(Locale.ROOT);
    }
}
