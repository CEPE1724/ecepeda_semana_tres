package com.uti.svcreservations.repository;

import com.uti.svcreservations.model.Reservation;
import com.uti.svcreservations.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByGuestEmailIgnoreCase(String guestEmail);

    boolean existsByGuestEmailIgnoreCaseAndRoomIdAndStatus(
            String guestEmail, Long roomId, ReservationStatus status);
}
