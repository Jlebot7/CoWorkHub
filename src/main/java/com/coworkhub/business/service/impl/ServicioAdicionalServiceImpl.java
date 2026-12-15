package com.coworkhub.business.service.impl;

import com.coworkhub.business.dto.ServicioRequest;
import com.coworkhub.business.dto.ServicioResponse;
import com.coworkhub.business.exception.BusinessRuleException;
import com.coworkhub.business.exception.NotFoundException;
import com.coworkhub.business.service.ServicioAdicionalService;
import com.coworkhub.business.support.Mappers;
import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ServicioAdicionalServiceImpl implements ServicioAdicionalService {

    private final AdditionalServiceRepository services;
    private final BookingRepository bookings;

    public ServicioAdicionalServiceImpl(AdditionalServiceRepository services, BookingRepository bookings) {
        this.services = services;
        this.bookings = bookings;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServicioResponse> listar() {
        return services.findAll().stream().map(Mappers::servicio).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ServicioResponse obtener(Long id) {
        return Mappers.servicio(find(id));
    }

    @Override
    public ServicioResponse crear(ServicioRequest request) {
        assertUnique(request.nombre(), null);
        AdditionalService entity = new AdditionalService();
        entity.setName(request.nombre().trim());
        entity.setUnitPrice(request.precioUnitario());
        return Mappers.servicio(services.save(entity));
    }

    @Override
    public ServicioResponse actualizar(Long id, ServicioRequest request) {
        AdditionalService entity = find(id);
        assertUnique(request.nombre(), id);
        entity.setName(request.nombre().trim());
        entity.setUnitPrice(request.precioUnitario());
        return Mappers.servicio(entity);
    }

    @Override
    public void eliminar(Long id) {
        AdditionalService entity = find(id);
        if (bookings.existsByItems_Service_Id(id)) {
            throw new BusinessRuleException("RN-12", "No se puede eliminar un servicio usado en reservas");
        }
        services.delete(entity);
    }

    private AdditionalService find(Long id) {
        return services.findById(id).orElseThrow(() -> new NotFoundException("No existe el servicio " + id));
    }

    private void assertUnique(String nombre, Long id) {
        String normalized = nombre.trim();
        boolean exists = id == null
                ? services.existsByNameIgnoreCase(normalized)
                : services.existsByNameIgnoreCaseAndIdNot(normalized, id);
        if (exists) {
            throw new BusinessRuleException("RN-11", "Ya existe un servicio con ese nombre");
        }
    }
}
