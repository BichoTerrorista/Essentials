package essentials.compat.modern;

import essentials.compat.Compat;
import java.math.BigDecimal;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

public final class ModelDataModern implements Compat.ModelData {

    @Override
    public String of(ItemMeta meta) {
        if (!meta.hasCustomModelDataComponent()) {
            return "";
        }
        CustomModelDataComponent component = meta.getCustomModelDataComponent();
        return Stream.concat(
                        component.getFloats().stream()
                                .map(value -> BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()),
                        component.getStrings().stream())
                .collect(Collectors.joining(", "));
    }
}