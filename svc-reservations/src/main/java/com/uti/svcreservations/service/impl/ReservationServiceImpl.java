package com.uti.svcreservations.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uti.svcreservations.dto.ReservationRequest;
import com.uti.svcreservations.dto.ReservationResponse;
import com.uti.svcreservations.exception.DuplicateActiveReservationException;
import com.uti.svcreservations.exception.InvalidDateRangeException;
import com.uti.svcreservations.exception.InvalidReservationStateException;
import com.uti.svcreservations.exception.ReservationNotFoundException;
import com.uti.svcreservations.mapper.ReservationMapper;
import com.uti.svcreservations.model.Reservation;
import com.uti.svcreservations.model.ReservationStatus;
import com.uti.svcreservations.repository.ReservationRepository;
import com.uti.svcreservations.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    private static final String CACHE_PREFIX = "reservations:";
    private static final long CACHE_TTL_SECONDS = 60;

    private final ReservationRepository reservationRepository;
    private final ReservationMapper reservationMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Override
    public ReservationResponse createReservation(ReservationRequest request) {
        if (!request.getCheckOutDate().isAfter(request.getCheckInDate())) {
            throw new InvalidDateRangeException("La fecha de salida debe ser posterior a la fecha de entrada");
        }

        boolean hasActiveReservation = reservationRepository.existsByGuestEmailIgnoreCaseAndRoomIdAndStatus(
                request.getGuestEmail(), request.getRoomId(), ReservationStatus.ACTIVE);
        if (hasActiveReservation) {
            throw new DuplicateActiveReservationException(
                    "El huesped ya tiene una reserva activa para esta habitacion");
        }

        Reservation reservation = reservationMapper.toEntity(request);
        Reservation saved = reservationRepository.save(reservation);

        cacheReservation(saved);
        return reservationMapper.toResponse(saved);
    }

    @Override
    public ReservationResponse getReservationById(Long id) {
        return reservationMapper.toResponse(findReservationWithCache(id));
    }

    @Override
    public List<ReservationResponse> getReservationsByGuestEmail(String email) {
        return reservationRepository.findByGuestEmailIgnoreCase(email).stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Override
    public ReservationResponse checkout(Long id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ReservationNotFoundException("Reserva no encontrada con id " + id));

        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new InvalidReservationStateException(
                    "Solo se puede hacer checkout de una reserva con estado ACTIVE");
        }

        reservation.setStatus(ReservationStatus.COMPLETED);
        Reservation saved = reservationRepository.save(reservation);

        redis.delete(CACHE_PREFIX + id);
        return reservationMapper.toResponse(saved);
    }

    private Reservation findReservationWithCache(Long id) {
        String cacheKey = CACHE_PREFIX + id;
        try {
            String cached = redis.opsForValue().get(cacheKey);
            if (cached != null) {
                return objectMapper.readValue(cached, Reservation.class);
            }
        } catch (Exception e) {
            redis.delete(cacheKey);
        }

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ReservationNotFoundException("Reserva no encontrada con id " + id));
        cacheReservation(reservation);
        return reservation;
    }

    private void cacheReservation(Reservation reservation) {
        try {
            redis.opsForValue().set(
                    CACHE_PREFIX + reservation.getId(),
                    objectMapper.writeValueAsString(reservation),
                    CACHE_TTL_SECONDS,
                    TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("No se pudo escribir cache de Redis para la reserva {}: {}", reservation.getId(), e.toString());
        }
    }
}
