package cl.duoc.pedidos360.analitica.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.pedidos360.analitica.dto.CambiarConsumidoresRequest;
import cl.duoc.pedidos360.analitica.dto.ConsumidorInfo;
import cl.duoc.pedidos360.analitica.service.ConsumidoresService;
import jakarta.validation.Valid;

/**
 * Lista los grupos de consumidores y cambia cuántos hay en cada uno (0 a 3).
 * Exige scope streaming.admin y grupo ADMIN.
 */
@RestController
@RequestMapping("/api/analitica/consumidores")
public class ConsumidorController {

    private final ConsumidoresService service;

    public ConsumidorController(ConsumidoresService service) {
        this.service = service;
    }

    @GetMapping
    public List<ConsumidorInfo> listar() {
        return service.listar();
    }

    @PutMapping("/{id}")
    public ConsumidorInfo cambiar(@PathVariable String id, @Valid @RequestBody CambiarConsumidoresRequest request) {
        return service.cambiarConcurrencia(id, request.consumidores());
    }
}
