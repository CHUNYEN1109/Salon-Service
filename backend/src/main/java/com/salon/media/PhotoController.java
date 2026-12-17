package com.salon.media;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    /** The client's photos, newest first (empty without photo consent). */
    @GetMapping("/clients/{clientId}/photos")
    public List<PhotoResponse> list(@PathVariable UUID clientId) {
        return photoService.listForClient(clientId);
    }

    /** Uploads a photo (max 20 MB). Needs photo consent; the file type is checked from its content. */
    @PostMapping(path = "/clients/{clientId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse upload(@PathVariable UUID clientId, @RequestPart("file") MultipartFile file,
            @RequestParam PhotoKind kind, @RequestParam(required = false) UUID visitId) throws IOException {
        return photoService.upload(clientId, kind, visitId, file.getBytes());
    }

    /** Deletes the photo, its file and any AI previews made from it. */
    @DeleteMapping("/photos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        photoService.delete(id);
    }
}
