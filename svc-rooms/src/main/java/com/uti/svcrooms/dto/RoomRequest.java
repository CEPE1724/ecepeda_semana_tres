package com.uti.svcrooms.dto;

import com.uti.svcrooms.model.RoomType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class RoomRequest {

    @NotBlank(message = "El numero de habitacion es requerido")
    private String roomNumber;

    @NotNull(message = "El tipo de habitacion es requerido")
    private RoomType type;

    @NotNull(message = "El precio por noche es requerido")
    @Positive(message = "El precio por noche debe ser mayor a cero")
    private Double pricePerNight;

    @NotNull(message = "La capacidad total es requerida")
    @Min(value = 1, message = "La capacidad total debe ser al menos 1")
    private Integer totalCapacity;

    @NotNull(message = "Las habitaciones disponibles son requeridas")
    @Min(value = 0, message = "Las habitaciones disponibles no pueden ser negativas")
    private Integer availableRooms;

    private Integer floor;

    private String description;
}
