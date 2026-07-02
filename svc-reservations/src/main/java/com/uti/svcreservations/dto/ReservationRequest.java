package com.uti.svcreservations.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ReservationRequest {

    @NotNull(message = "El id de la habitacion es requerido")
    private Long roomId;

    @NotBlank(message = "El nombre del huesped es requerido")
    private String guestName;

    @NotBlank(message = "El email del huesped es requerido")
    @Email(message = "El formato del email es invalido")
    private String guestEmail;

    @NotNull(message = "La fecha de entrada es requerida")
    private LocalDate checkInDate;

    @NotNull(message = "La fecha de salida es requerida")
    private LocalDate checkOutDate;
}
