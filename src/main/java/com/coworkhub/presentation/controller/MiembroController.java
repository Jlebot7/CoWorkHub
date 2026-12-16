package com.coworkhub.presentation.controller;

import com.coworkhub.business.dto.ConsumoResponse;
import com.coworkhub.business.dto.MiembroRequest;
import com.coworkhub.business.dto.MiembroResponse;
import com.coworkhub.business.dto.MiembroUpdateRequest;
import com.coworkhub.business.service.MiembroService;
import com.coworkhub.persistence.entity.MemberStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/miembros")
@Tag(name = "Miembros", description = "Gestión de miembros, estados y consumo mensual")
public class MiembroController {

    private final MiembroService miembroService;

    public MiembroController(MiembroService miembroService) {
        this.miembroService = miembroService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Listar miembros con filtros opcionales")
    public ResponseEntity<List<MiembroResponse>> listar(
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) MemberStatus estado
    ) {
        return ResponseEntity.ok(miembroService.listar(nombre, estado));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ownership.canAccessMember(#id)")
    @Operation(summary = "Obtener detalle de un miembro")
    public ResponseEntity<MiembroResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(miembroService.obtener(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Registrar un miembro y su cuenta de usuario")
    public ResponseEntity<MiembroResponse> crear(@Valid @RequestBody MiembroRequest request) {
        MiembroResponse created = miembroService.crear(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Actualizar los datos o el plan de un miembro")
    public ResponseEntity<MiembroResponse> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody MiembroUpdateRequest request
    ) {
        return ResponseEntity.ok(miembroService.actualizar(id, request));
    }

    @PatchMapping("/{id}/suspender")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Suspender un miembro")
    public ResponseEntity<MiembroResponse> suspender(@PathVariable Long id) {
        return ResponseEntity.ok(miembroService.suspender(id));
    }

    @PatchMapping("/{id}/activar")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Activar un miembro")
    public ResponseEntity<MiembroResponse> activar(@PathVariable Long id) {
        return ResponseEntity.ok(miembroService.activar(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @Operation(summary = "Eliminar un miembro sin reservas")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        miembroService.eliminar(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/consumo")
    @PreAuthorize("@ownership.canAccessMember(#id)")
    @Operation(summary = "Consultar el consumo mensual de horas del miembro")
    public ResponseEntity<ConsumoResponse> consumo(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes
    ) {
        return ResponseEntity.ok(miembroService.consumo(id, mes));
    }
}
