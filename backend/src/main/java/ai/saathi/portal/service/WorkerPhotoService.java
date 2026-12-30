package ai.saathi.portal.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.WorkerProfileRepository;
import ai.saathi.portal.storage.PrivateEvidenceStorage;

@Service
public class WorkerPhotoService {
    private static final long MAX_PHOTO_BYTES = 2 * 1024 * 1024;
    private final WorkerProfileRepository workerProfileRepository;
    private final PrivateEvidenceStorage storage;

    public WorkerPhotoService(
            WorkerProfileRepository workerProfileRepository,
            PrivateEvidenceStorage storage) {
        this.workerProfileRepository = workerProfileRepository;
        this.storage = storage;
    }

    @Transactional
    public void upload(UUID userId, MultipartFile file) throws IOException {
        WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        if (file.isEmpty() || file.getSize() > MAX_PHOTO_BYTES) {
            throw new InvalidRequestException("The profile photo must be a non-empty image of at most 2 MB.");
        }
        String contentType = detectImageType(file);
        String newKey = UUID.randomUUID().toString();
        try (InputStream input = file.getInputStream()) {
            storage.store(input, newKey);
        }
        String previousKey = profile.replacePhoto(newKey, contentType);
        if (previousKey != null) {
            storage.delete(previousKey);
        }
    }

    @Transactional
    public void delete(UUID userId) throws IOException {
        WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        String previousKey = profile.replacePhoto(null, null);
        if (previousKey != null) {
            storage.delete(previousKey);
        }
    }

    @Transactional(readOnly = true)
    public PhotoContent getMine(UUID userId) throws IOException {
        WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        return read(profile);
    }

    @Transactional(readOnly = true)
    public PhotoContent getVisibleToEmployer(UUID profileId) throws IOException {
        WorkerProfile profile = workerProfileRepository.findById(profileId)
                .filter(item -> item.getVisibility() == ProfileVisibility.VISIBLE_TO_EMPLOYERS
                        && item.getUserAccount().getStatus()
                                == ai.saathi.portal.entity.AccountStatus.ACTIVE
                        && item.getUserAccount().isPhoneVerified())
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        return read(profile);
    }

    private PhotoContent read(WorkerProfile profile) throws IOException {
        String key = profile.getPhotoObjectKey();
        if (key == null) {
            throw new ResourceNotFoundException("The profile photo was not found.");
        }
        try (InputStream input = storage.open(key)) {
            return new PhotoContent(input.readAllBytes(), profile.getPhotoContentType());
        }
    }

    private String detectImageType(MultipartFile file) throws IOException {
        byte[] header = new byte[8];
        int read;
        try (InputStream stream = file.getInputStream()) {
            read = stream.read(header);
        }
        if (read >= 3
                && (header[0] & 0xff) == 0xff
                && (header[1] & 0xff) == 0xd8
                && (header[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (read == 8
                && (header[0] & 0xff) == 0x89
                && header[1] == 'P'
                && header[2] == 'N'
                && header[3] == 'G'
                && (header[4] & 0xff) == 0x0d
                && (header[5] & 0xff) == 0x0a
                && (header[6] & 0xff) == 0x1a
                && (header[7] & 0xff) == 0x0a) {
            return "image/png";
        }
        throw new InvalidRequestException("Only JPEG or PNG profile photos are accepted.");
    }

    public record PhotoContent(byte[] bytes, String contentType) {
    }
}
