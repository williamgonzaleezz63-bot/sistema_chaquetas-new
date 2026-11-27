package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.Satelite;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SateliteRepository extends JpaRepository<Satelite, Integer> {
}
