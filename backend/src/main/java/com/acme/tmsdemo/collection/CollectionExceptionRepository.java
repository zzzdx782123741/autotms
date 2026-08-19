package com.acme.tmsdemo.collection;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CollectionExceptionRepository extends JpaRepository<CollectionException, Long> {
    List<CollectionException> findAllByOrderByCreatedAtDesc();
}
