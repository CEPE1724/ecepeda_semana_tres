package com.uti.svcrooms.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.uti.svcrooms.dto.AvailabilityResponse;
import com.uti.svcrooms.dto.AvailabilityUpdateRequest;
import com.uti.svcrooms.dto.RoomRequest;
import com.uti.svcrooms.dto.RoomResponse;
import com.uti.svcrooms.exception.DuplicateRoomNumberException;
import com.uti.svcrooms.exception.InvalidAvailabilityException;
import com.uti.svcrooms.exception.RoomNotFoundException;
import com.uti.svcrooms.mapper.RoomMapper;
import com.uti.svcrooms.model.Room;
import com.uti.svcrooms.repository.RoomRepository;
import com.uti.svcrooms.service.RoomService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoomServiceImpl implements RoomService {

    private static final String CACHE_PREFIX = "rooms:";
    private static final String CACHE_ALL_KEY = "rooms:all";
    private static final long CACHE_TTL_SECONDS = 60;

    private final RoomRepository roomRepository;
    private final RoomMapper roomMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Override
    public RoomResponse createRoom(RoomRequest request) {
        if (roomRepository.existsByRoomNumber(request.getRoomNumber())) {
            throw new DuplicateRoomNumberException(
                    "Ya existe una habitacion con el numero " + request.getRoomNumber());
        }
        if (request.getAvailableRooms() > request.getTotalCapacity()) {
            throw new InvalidAvailabilityException(
                    "Las habitaciones disponibles no pueden superar la capacidad total");
        }

        Room room = roomMapper.toEntity(request);
        Room saved = roomRepository.save(room);
        invalidateListCache();
        return roomMapper.toResponse(saved);
    }

    @Override
    public List<RoomResponse> getAllRooms() {
        String cached = safeGet(CACHE_ALL_KEY);
        if (cached != null) {
            try {
                List<Room> rooms = objectMapper.readValue(cached, new TypeReference<List<Room>>() {
                });
                return rooms.stream().map(roomMapper::toResponse).toList();
            } catch (Exception e) {
                redis.delete(CACHE_ALL_KEY);
            }
        }

        List<Room> rooms = roomRepository.findAll();
        safeSet(CACHE_ALL_KEY, rooms);
        return rooms.stream().map(roomMapper::toResponse).toList();
    }

    @Override
    public RoomResponse getRoomById(Long id) {
        return roomMapper.toResponse(findRoomWithCache(id));
    }

    @Override
    public AvailabilityResponse getAvailability(Long id) {
        Room room = findRoomWithCache(id);
        return buildAvailabilityResponse(room);
    }

    @Override
    public AvailabilityResponse updateAvailability(Long id, AvailabilityUpdateRequest request) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new RoomNotFoundException("Habitacion no encontrada con id " + id));

        Integer newAvailability = request.getAvailableRooms();
        if (newAvailability < 0) {
            throw new InvalidAvailabilityException("Las habitaciones disponibles no pueden ser negativas");
        }
        if (newAvailability > room.getTotalCapacity()) {
            throw new InvalidAvailabilityException(
                    "Las habitaciones disponibles no pueden superar la capacidad total");
        }

        room.setAvailableRooms(newAvailability);
        Room saved = roomRepository.save(room);

        redis.delete(CACHE_PREFIX + id);
        invalidateListCache();

        return buildAvailabilityResponse(saved);
    }

    private Room findRoomWithCache(Long id) {
        String cacheKey = CACHE_PREFIX + id;
        String cached = safeGet(cacheKey);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, Room.class);
            } catch (Exception e) {
                redis.delete(cacheKey);
            }
        }

        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new RoomNotFoundException("Habitacion no encontrada con id " + id));
        safeSet(cacheKey, room);
        return room;
    }

    private AvailabilityResponse buildAvailabilityResponse(Room room) {
        return AvailabilityResponse.builder()
                .roomId(room.getId())
                .available(room.getAvailableRooms() > 0)
                .availableRooms(room.getAvailableRooms())
                .build();
    }

    private void invalidateListCache() {
        redis.delete(CACHE_ALL_KEY);
    }

    private String safeGet(String key) {
        try {
            return redis.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("No se pudo leer cache de Redis para la clave {}: {}", key, e.toString());
            return null;
        }
    }

    private void safeSet(String key, Object value) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("No se pudo escribir cache de Redis para la clave {}: {}", key, e.toString());
        }
    }
}
