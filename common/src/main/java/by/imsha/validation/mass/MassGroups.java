package by.imsha.validation.mass;

import jakarta.validation.GroupSequence;
import jakarta.validation.groups.Default;

/**
 * Группы валидаций для месс
 */
public class MassGroups {

    /**
     * Относящиеся к периодическим мессам
     */
    public interface Periodic {
    }

    /**
     * Относящиеся к одинарным мессам
     */
    public interface Single {
    }

    /**
     * Проверки дублирования (тяжёлая проверка, так как потребуется обратиться к хранилищу)
     */
    public interface Duplicate {
    }

    @GroupSequence({Default.class, Duplicate.class})
    public interface ScheduleWrite {
    }

}
