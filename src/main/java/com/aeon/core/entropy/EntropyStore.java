package com.aeon.core.entropy;


import jdk.jfr.Category;
import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.Serializer;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.concurrent.ConcurrentMap;

@Component
public class EntropyStore {

    public DB createShadowStore(String timeLineId){
        return DBMaker
                .fileDB(new File("aeon_shadow_"+timeLineId+".db"))
                .fileDeleteAfterClose().make();
    }

    public void saveData(DB db, String key, String value){
        ConcurrentMap<String, String> map = db.hashMap("shadow_map",
                Serializer.STRING,
                Serializer.STRING)
                .createOrOpen();

        map.put(key, value);
        db.commit();
    }
}
