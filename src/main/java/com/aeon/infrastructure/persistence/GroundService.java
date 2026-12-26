package com.aeon.infrastructure.persistence;

import org.springframework.stereotype.Service;

@Service
public class GroundService {
    public String compute(String id){
        try{
            Thread.sleep(200);
        }
        catch(InterruptedException e){Thread.currentThread().interrupt();}
        return "GROUND_TRUTH_STATE_"+id;
    }
}
