package com.uti.svcrooms.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AvailabilityUpdateRequest {

    @NotNull(message = "La cantidad de habitaciones disponibles es requerida")
    @Min(value = 0, message = "Las habitaciones disponibles no pueden ser negativas")
    private Integer availableRooms;
}
