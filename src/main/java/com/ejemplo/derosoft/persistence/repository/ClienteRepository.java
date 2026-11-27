package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClienteRepository extends JpaRepository<Cliente, Integer> {
}
