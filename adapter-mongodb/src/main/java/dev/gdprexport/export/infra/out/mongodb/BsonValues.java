package dev.gdprexport.export.infra.out.mongodb;

import dev.gdprexport.export.domain.DataRecord;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class BsonValues {

    private BsonValues() {
    }

    static DataRecord toRecord(Document document) {
        return DataRecord.of(toMap(document));
    }

    private static Map<String, Object> toMap(Map<String, Object> document) {
        Map<String, Object> fields = new LinkedHashMap<>();
        document.forEach((name, value) -> fields.put(name, plain(value)));
        return fields;
    }

    private static Object plain(Object value) {
        return switch (value) {
            case null -> null;
            case ObjectId id -> id.toHexString();
            case Decimal128 decimal -> decimal.bigDecimalValue();
            case Document nested -> toMap(nested);
            case List<?> list -> list.stream().map(BsonValues::plain).toList();
            default -> value;
        };
    }
}
