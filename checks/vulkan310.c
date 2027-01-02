// Probe in the PS2 process before Play! creates its GS thread. No Java exception
// can catch an uncaught C++ exception on that thread. Match the mobile backend.
#include <jni.h>
#include <vulkan/vulkan.h>
#include <stdint.h>

static VkResult probe_device(VkInstance instance) {
    VkPhysicalDevice physical[8];
    uint32_t count = 8;
    VkResult result = vkEnumeratePhysicalDevices(instance, &count, physical);
    if (result != VK_SUCCESS || count == 0) return VK_ERROR_INITIALIZATION_FAILED;
    VkPhysicalDeviceFeatures supported;
    vkGetPhysicalDeviceFeatures(physical[0], &supported);
    if (!supported.fragmentStoresAndAtomics) return VK_ERROR_FEATURE_NOT_PRESENT;
    VkQueueFamilyProperties queue;
    uint32_t families = 1;
    vkGetPhysicalDeviceQueueFamilyProperties(physical[0], &families, &queue);
    if (!families || !queue.queueCount || !(queue.queueFlags & VK_QUEUE_GRAPHICS_BIT))
        return VK_ERROR_INITIALIZATION_FAILED;
    float priority = 1.0f;
    VkDeviceQueueCreateInfo queues = {
        .sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO, .queueCount = 1,
        .queueFamilyIndex = 0, .pQueuePriorities = &priority
    };
    const char *swapchain = VK_KHR_SWAPCHAIN_EXTENSION_NAME;
    VkPhysicalDeviceFeatures features = {.fragmentStoresAndAtomics = VK_TRUE};
    VkDeviceCreateInfo deviceInfo = {
        .sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO,
        .pQueueCreateInfos = &queues, .queueCreateInfoCount = 1,
        .ppEnabledExtensionNames = &swapchain, .enabledExtensionCount = 1,
        .pEnabledFeatures = &features
    };
    VkDevice device = VK_NULL_HANDLE;
    result = vkCreateDevice(physical[0], &deviceInfo, NULL, &device);
    if (result == VK_SUCCESS) vkDestroyDevice(device, NULL);
    return result;
}

JNIEXPORT jint JNICALL
Java_app_launcherstation_mobile_Ps2Player_probeVulkan(JNIEnv *env, jclass klass) {
    (void)env; (void)klass;
    const char *extensions[] = {
        VK_KHR_SURFACE_EXTENSION_NAME,
        VK_KHR_GET_PHYSICAL_DEVICE_PROPERTIES_2_EXTENSION_NAME,
        "VK_KHR_android_surface"
    };
    VkApplicationInfo app = {
        .sType = VK_STRUCTURE_TYPE_APPLICATION_INFO,
        .pApplicationName = "Play!", .pEngineName = "Play!", .apiVersion = VK_API_VERSION_1_0
    };
    VkInstanceCreateInfo config = {
        .sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO, .pApplicationInfo = &app,
        .enabledExtensionCount = 3, .ppEnabledExtensionNames = extensions
    };
    VkInstance instance = VK_NULL_HANDLE;
    VkResult result = vkCreateInstance(&config, NULL, &instance);
    if (result != VK_SUCCESS) return result;
    result = probe_device(instance);
    vkDestroyInstance(instance, NULL);
    return result;
}
