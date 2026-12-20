package com.example.old.wc_bank_cms.repository;

import com.example.old.wc_bank_cms.entity.ProcessingCache;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProcessingCacheRepository extends MongoRepository<ProcessingCache, String> {

    public ProcessingCache findByCmsIdAndChangeStatus(String cmsId, String changeStatus);
}
