package com.smartinventory.repository;

import com.smartinventory.entity.UnitsString;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnitsStringRepository extends JpaRepository<UnitsString, Integer> {

    List<UnitsString> findByStatusFlagOrderByIdDesc(int statusFlag);

    Optional<UnitsString> findByIdAndStatusFlag(Integer id, int statusFlag);
}
