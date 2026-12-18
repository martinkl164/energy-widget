package cz.hdo.widget;

/** Souvislý úsek nízkého tarifu během jednoho dne, v minutách od půlnoci: [start, end). */
final class Segment {
    final int start;
    final int end;

    Segment(int start, int end) {
        this.start = start;
        this.end = end;
    }

    int length() {
        return end - start;
    }

    boolean contains(int minuteOfDay) {
        return minuteOfDay >= start && minuteOfDay < end;
    }

    boolean isOverAt(int minuteOfDay) {
        return minuteOfDay >= end;
    }

    /** "13:00–15:00" */
    String label() {
        return HdoFormat.time(start) + "–" + HdoFormat.time(end);
    }
}
