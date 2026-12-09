package com.librasmart.plume.trip.repository;

import com.librasmart.plume.trip.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> { }
