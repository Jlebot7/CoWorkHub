package com.coworkhub.presentation.controller;

import com.coworkhub.business.dto.EquipamientoRequest;
import com.coworkhub.business.dto.EquipamientoResponse;
import com.coworkhub.business.service.EquipamientoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/equipamientos")
@Tag(name = "Equipamientos", description = "Gestión del catálogo de equipamientos")
public class EquipamientoController {

    private final EquipamientoService equipamientoService;

    public EquipamientoController(EquipamientoService equipamientoService) {
        this.equipamientoService = equipamientoService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    @Operation(summary = "Listar todos los equipamientos")
    public ResponseEntity<List<EquipamientoResponse>> listar() {
        return ResponseEntity.ok(equipamientoService.listar());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','MEMBER')")
    @Operation(summary = "Obtener un equipamiento por id")
    public ResponseEntity<EquipamientoResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(equipamientoService.obtener(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crear un equipamiento")
    public ResponseEntity<EquipamientoResponse> crear(@Valid @RequestBody EquipamientoRequest request) {
        EquipamientoResponse created = equipamientoService.crear(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Actualizar un equipamiento")
    public ResponseEntity<EquipamientoResponse> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody EquipamientoRequest request
    ) {
        return ResponseEntity.ok(equipamientoService.actualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Eliminar un equipamiento")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        equipamientoService.eliminar(id);
        return ResponseEntity.ok().build();
    }
}
