package dev.gdprexport.export.infra.out.mongodb;

import dev.gdprexport.export.domain.FetchException;
import com.mongodb.MongoException;
import com.mongodb.client.MongoDatabase;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.port.out.FetchDatasetPort;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.mongodb.client.model.Filters.eq;

public class MongoFetchAdapter implements FetchDatasetPort {

    private static final String OBJECT_ID_FIELD = "_id";

    private final String source;
    private final MongoDatabase database;

    public MongoFetchAdapter(String source, MongoDatabase database) {
        this.source = source;
        this.database = database;
    }

    @Override
    public boolean supports(String source) {
        return this.source.equals(source);
    }

    @Override
    public Stream<DataRecord> fetch(DatasetSpec dataset, Object key) {
        try {
            List<Document> documents = database.getCollection(dataset.entity())
                    .find(eq(dataset.matchField(), filterValue(dataset.matchField(), key)))
                    .into(new ArrayList<>());
            return documents.stream().map(BsonValues::toRecord);
        } catch (MongoException failure) {
            throw new FetchException(dataset.name(), failure);
        }
    }

    private static Object filterValue(String field, Object key) {
        return OBJECT_ID_FIELD.equals(field) && key instanceof String text && ObjectId.isValid(text)
                ? new ObjectId(text)
                : key;
    }
}
