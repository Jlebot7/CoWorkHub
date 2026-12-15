package com.coworkhub.presentation.controller;

import com.coworkhub.business.dto.ReservaRequest;
import com.coworkhub.business.dto.ReservaResponse;
import com.coworkhub.business.dto.ServicioItemRequest;
import com.coworkhub.business.service.ReservaService;
import com.coworkhub.persistence.entity.BookingStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reservas")
@Tag(name = "Reservas", description = "Ciclo de vida de reservas y servicios adicionales")
public class ReservaController {

    private final ReservaService reservaService;

    public ReservaController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @PostMapping
    @PreAuthorize("@ownership.canBookFor(#request)")
    @Operation(summary = "Crear una reserva")
    public ResponseEntity<ReservaResponse> crear(@Valid @RequestBody ReservaRequest request) {
        ReservaResponse created = reservaService.crear(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    @Operation(summary = "Listar reservas según rol y filtros")
    public ResponseEntity<List<ReservaResponse>> listar(
            @RequestParam(required = false) Long miembroId,
            @RequestParam(required = false) Long salaId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) BookingStatus estado
    ) {
        return ResponseEntity.ok(reservaService.listar(miembroId, salaId, fecha, estado));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ownership.canAccessBooking(#id)")
    @Operation(summary = "Obtener una reserva por id")
    public ResponseEntity<ReservaResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(reservaService.obtener(id));
    }

    @PostMapping("/{id}/servicios")
    @PreAuthorize("@ownership.canAccessBooking(#id)")
    @Operation(summary = "Agregar o incrementar un servicio adicional en una reserva pendiente")
    public ResponseEntity<ReservaResponse> agregarServicio(
            @PathVariable Long id,
            @Valid @RequestBody ServicioItemRequest request
    ) {
        return ResponseEntity.ok(reservaService.agregarServicio(id, request));
    }

    @DeleteMapping("/{id}/servicios/{servicioId}")
    @PreAuthorize("@ownership.canAccessBooking(#id)")
    @Operation(summary = "Quitar un servicio adicional de una reserva pendiente")
    public ResponseEntity<ReservaResponse> quitarServicio(
            @PathVariable Long id,
            @PathVariable Long servicioId
    ) {
        return ResponseEntity.ok(reservaService.quitarServicio(id, servicioId));
    }

    @PostMapping("/{id}/confirmar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Confirmar una reserva pendiente")
    public ResponseEntity<ReservaResponse> confirmar(@PathVariable Long id) {
        return ResponseEntity.ok(reservaService.confirmar(id));
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("@ownership.canAccessBooking(#id)")
    @Operation(summary = "Cancelar una reserva aplicando la regla de anticipación y cargo")
    public ResponseEntity<ReservaResponse> cancelar(@PathVariable Long id) {
        return ResponseEntity.ok(reservaService.cancelar(id));
    }

    @PostMapping("/{id}/completar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Marcar una reserva confirmada como completada")
    public ResponseEntity<ReservaResponse> completar(@PathVariable Long id) {
        return ResponseEntity.ok(reservaService.completar(id));
    }
}
