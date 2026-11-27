package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.BomReceta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BomRecetaRepository extends JpaRepository<BomReceta, Integer> {
    List<BomReceta> findAllByVariante_Id(int varianteId);
    void deleteAllByVariante_Id(int varianteId);
}
