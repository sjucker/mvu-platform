package ch.mvurdorf.platform.supporter;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;

@Data
@AllArgsConstructor
public class SupporterEditDto {
    private final Long id;
    private String anrede;
    private String vorname;
    private String nachname;
    private String strasse;
    private String strasseNr;
    private String plz;
    private String ort;
    private String email;
    private LocalDate birthday;
    private String bemerkung;
    private boolean kommunikationPost;
    private boolean kommunikationEmail;
}
