package ch.mvurdorf.platform.noten;


import java.util.List;

public record NotenDuplicateGroupDto(Long kompositionId,
                                     List<NotenPdfDto> notenPdfs) {

    public String kompositionTitel() {
        return notenPdfs.getFirst().kompositionTitel();
    }

    public String description() {
        return notenPdfs.getFirst().description();
    }
}
