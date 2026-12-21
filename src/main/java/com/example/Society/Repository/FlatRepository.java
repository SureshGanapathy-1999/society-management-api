package com.example.Society.Repository;

import com.example.Society.Model.Flat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public interface FlatRepository extends JpaRepository<Flat,Long> {

    List<Flat> findByWingId(Long wingId);

    boolean existsByWingIdAndFlatNumber(Long wingId, String flatNumber);

    boolean existsByOwnerId(Long ownerId);

    List<Flat> findByOwner_User_Username(String username);

    boolean existsByFlatNumber(String flatNumber);

    Optional<Flat> findByFlatNumber(String flatNumber);
}
